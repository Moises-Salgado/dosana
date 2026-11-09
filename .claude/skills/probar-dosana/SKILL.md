---
name: probar-dosana
description: Compilar, instalar y verificar Dosana (antes FarmaTrack) en el HONOR 400 del usuario o en el emulador con sus tamaños de pantalla (incluye capturas, navegación por texto, base de datos, build release y migración de datos desde FarmaTrack). Usar al terminar cualquier cambio de UI o datos, o cuando el usuario diga que el celular está conectado.
---

# Probar Dosana en dispositivo

Entorno: Windows + Git Bash. Antes de Gradle: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.

```bash
ADB=/c/Users/misb_/AppData/Local/Android/Sdk/platform-tools/adb.exe
PHONE=AX3C025C18001274        # HONOR 400 (DNY-NX9), Android 16, 1264x2736 @ 560 dpi (~361 dp)
EMU=emulator-5554             # AVD Pixel_8_Pro
APK='C:\Users\misb_\AppData\Local\dosana-build\app\outputs\apk\debug\app-debug.apk'
REL='C:\Users\misb_\AppData\Local\dosana-build\app\outputs\apk\release\app-release.apk'
SKILL=".claude/skills/probar-dosana/scripts"
```

Pasar a `adb install` la ruta con formato Windows (`C:\...`): con `/c/...` adb responde "failed to stat".

## Instalar en el teléfono del usuario

1. `$ADB devices -l`. Si sale `unauthorized`, el usuario debe desbloquear el teléfono y aceptar "Permitir siempre desde este equipo" (si no aparece: Opciones de desarrollador → Revocar autorizaciones y reconectar el cable).
2. `./gradlew assembleDebug` y luego `$ADB -s $PHONE install -r "$APK"` (`-r` conserva los datos). Con el emulador abierto, siempre usar `-s`.
3. Abrir con `am start -W -n com.dosana.app/.MainActivity` y revisar `logcat -d | grep "FATAL EXCEPTION"`.
4. Para capturar: verificar antes `dumpsys power | grep mWakefulness` (si es `Dozing`, la captura sale negra; no desbloquear el teléfono del usuario).

El build debug y el release tienen firmas distintas: para pasar de uno a otro hay que desinstalar (se pierden los datos). En el teléfono del usuario usar siempre el debug, salvo que pida otra cosa.

Recordatorio útil para el usuario: en HONOR conviene "Inicio de aplicaciones → gestión manual" para Dosana y conceder las alarmas exactas (la app tiene una guía en Ajustes → Recordatorios).

## Migrar los datos desde FarmaTrack (com.farmatrack.app)

Ambas apps en debug; abrir Dosana una vez para que exista su carpeta. Luego:
`bash $SKILL/migrate_from_farmatrack.sh <serial> <carpeta_temporal>` copia `farmatrack.db` (consolidando el WAL) a `databases/dosana.db` y las preferencias; al abrir Dosana, Room migra a la versión 4 y el perfil del paciente pasa al perfil 1. Verificar con la base (abajo): `user_version` 4, tabla `profiles`, mismos medicamentos y tomas. Recién entonces ofrecer desinstalar FarmaTrack (lo decide el usuario).

## Emulador con las pantallas que importan

Arranque sin ventana (en segundo plano): `emulator.exe -avd Pixel_8_Pro -no-window -gpu swiftshader_indirect -no-audio -no-boot-anim -no-snapshot-save`.
Esperar: `$ADB -s $EMU wait-for-device` y `shell 'while [ -z "$(getprop sys.boot_completed)" ]; do sleep 2; done'`.
Mantener encendido: `input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard; svc power stayon true`.
Idioma de la app: `cmd locale set-app-locales com.dosana.app --locales es-CL` (o `en-US`, `pt-BR`). El emulador está en inglés: sin esto la app sale en inglés.

| Caso | Comandos (`$ADB -s $EMU shell ...`) |
|---|---|
| HONOR 400 del usuario | `wm size 1264x2736; wm density 560; settings put system font_scale 1.0` |
| Extremo (teléfono chico, letra grande) | `wm size 1080x2400; wm density 540; settings put system font_scale 1.3` |
| Tablet horizontal (riel lateral) | `wm size 2560x1600; wm density 320` |
| Restaurar | `wm size reset; wm density reset; settings put system font_scale 1.0` |

Cambiar el tamaño justo tras el arranque puede mostrar "System UI isn't responding": tocar "Wait".
El emulador es lento (swiftshader + build debug): esperar 10–15 s tras abrir la app y 3–5 s tras cada toque antes de capturar, o la captura sale a mitad de una animación.

## Navegar y capturar

- `python -P $SKILL/ui.py tap "Doctor"` toca por texto; `--desc` busca en content-description, `--index N` elige entre varias coincidencias, `--wait S` reintenta hasta S segundos. `ui.py texts` lista lo visible con coordenadas. `ANDROID_SERIAL` elige el dispositivo (por defecto el emulador).
- Ajustes, Historial y el selector de perfil están en la cabecera de *Hoy*.
- Captura: `$ADB -s $EMU exec-out screencap -p > shots/x.png`.
- Ver varias juntas: `python -P $SKILL/montage.py salida.png a.png b.png ...` (requiere Pillow). Revisar en especial palabras partidas, textos cortados y plurales ("1 caja", "0 comprimidos").
- Ejecutar Python con `-P` y nunca desde una carpeta con archivos que sombreen la biblioteca estándar (un `inspect.py` rompió Pillow).
- Datos de ejemplo (solo debug): Ajustes → Datos → Cargar datos de ejemplo.

## Base de datos (emulador o teléfono debug)

Leer: `MSYS_NO_PATHCONV=1 $ADB exec-out run-as com.dosana.app cat databases/dosana.db > db/dosana.db` (copiar también `-wal` y `-shm`) y abrir con `sqlite3` de Python (`pragma user_version` = versión de Room, hoy 4).
Modificar para forzar estados (p. ej. una toma atrasada): editar la copia, `pragma wal_checkpoint(TRUNCATE)` + `journal_mode=DELETE`, subirla con `exec-in run-as com.dosana.app sh -c 'cat > databases/dosana.db'` y borrar `-wal`/`-shm` con la app detenida.

## Release

`./gradlew bundleRelease assembleRelease` (R8). Firma con `%USERPROFILE%\.dosana\keystore.properties`. Para probarlo: desinstalar el debug del emulador, instalar `$REL`, recorrer onboarding → agregar medicamento → pestañas, y buscar `FATAL` en logcat (R8 puede romper reflexión: Room, serialización, Glance).

## Problemas conocidos

- Git Bash convierte rutas `/sdcard/...`: anteponer `MSYS_NO_PATHCONV=1`.
- Si Android Studio también usa adb, el daemon puede reiniciarse ("protocol fault"): repetir el comando.
- La salida de Gradle filtrada con `grep` puede ocultar fallos de instalación: confirmar con `dumpsys package com.dosana.app | grep lastUpdateTime`.
