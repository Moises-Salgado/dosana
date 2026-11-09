"""Toca elementos del emulador por su texto o descripción (usa uiautomator dump).

Uso: python ui.py tap "Texto" [--desc] [--index N] [--wait SEGUNDOS]
     python ui.py find "Texto"
     python ui.py texts
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

ADB = r"C:\Users\misb_\AppData\Local\Android\Sdk\platform-tools\adb.exe"
SERIAL = os.environ.get("ANDROID_SERIAL", "emulator-5554")


def adb(*args, binary=False):
    out = subprocess.run([ADB, "-s", SERIAL, *args], capture_output=True)
    return out.stdout if binary else out.stdout.decode("utf-8", "replace")


def dump(retries=6):
    for _ in range(retries):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        xml = adb("shell", "cat", "/sdcard/ui.xml")
        if xml.strip().startswith("<?xml"):
            return ET.fromstring(xml[xml.index("<"):])
        time.sleep(1.5)
    raise SystemExit("no se pudo leer la pantalla")


def nodes(root):
    for n in root.iter("node"):
        yield n


def center(node):
    x1, y1, x2, y2 = map(int, re.findall(r"\d+", node.get("bounds")))
    return (x1 + x2) // 2, (y1 + y2) // 2


def find(text, use_desc=False):
    root = dump()
    key = "content-desc" if use_desc else "text"
    exact = [n for n in nodes(root) if n.get(key, "") == text]
    if exact:
        return exact
    return [n for n in nodes(root) if text.lower() in n.get(key, "").lower()]


def main():
    cmd = sys.argv[1]
    if cmd == "texts":
        root = dump()
        for n in nodes(root):
            t = n.get("text") or n.get("content-desc")
            if t:
                print(center(n), repr(t))
        return
    text = sys.argv[2]
    use_desc = "--desc" in sys.argv
    index = int(sys.argv[sys.argv.index("--index") + 1]) if "--index" in sys.argv else 0
    wait = float(sys.argv[sys.argv.index("--wait") + 1]) if "--wait" in sys.argv else 0
    deadline = time.time() + wait
    found = find(text, use_desc)
    while not found and time.time() < deadline:
        time.sleep(1.5)
        found = find(text, use_desc)
    if not found:
        raise SystemExit(f"no encontrado: {text}")
    x, y = center(found[min(index, len(found) - 1)])
    if cmd == "find":
        print(x, y)
    elif cmd == "tap":
        adb("shell", "input", "tap", str(x), str(y))
        print("tap", text, x, y)


if __name__ == "__main__":
    main()
