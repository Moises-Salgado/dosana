#!/usr/bin/env bash
# Copia los datos de la app antigua (com.farmatrack.app) a Dosana (com.dosana.app) en un
# dispositivo conectado. Ambas deben ser builds de depuración (run-as). Uso:
#   migrate_from_farmatrack.sh <serial> <carpeta_temporal>
set -euo pipefail
SERIAL="$1"
TMP="$2"
ADB="/c/Users/misb_/AppData/Local/Android/Sdk/platform-tools/adb.exe"
OLD=com.farmatrack.app
NEW=com.dosana.app
mkdir -p "$TMP"
export MSYS_NO_PATHCONV=1

"$ADB" -s "$SERIAL" shell am force-stop "$OLD" || true
"$ADB" -s "$SERIAL" shell am force-stop "$NEW" || true

# 1) Base de datos: se copian db + wal + shm y se consolidan en un solo archivo.
for f in farmatrack.db farmatrack.db-wal farmatrack.db-shm; do
  "$ADB" -s "$SERIAL" exec-out run-as "$OLD" cat "databases/$f" > "$TMP/$f" 2>/dev/null || rm -f "$TMP/$f"
done
python -P - "$TMP" <<'PY'
import sqlite3, sys, os
tmp = sys.argv[1]
c = sqlite3.connect(os.path.join(tmp, "farmatrack.db"))
c.execute("pragma wal_checkpoint(TRUNCATE)")
c.execute("pragma journal_mode=DELETE")
print("version", c.execute("pragma user_version").fetchone()[0], "meds", c.execute("select count(*) from medications").fetchone()[0])
c.close()
PY

# 2) Preferencias (moneda, tema, datos del paciente: Dosana los pasa al perfil 1 al iniciar).
"$ADB" -s "$SERIAL" exec-out run-as "$OLD" cat files/datastore/settings.preferences_pb > "$TMP/settings.preferences_pb" || true

# 3) Escritura en Dosana (la app debe haberse abierto una vez para que exista su carpeta).
"$ADB" -s "$SERIAL" shell run-as "$NEW" mkdir -p databases files/datastore
"$ADB" -s "$SERIAL" shell run-as "$NEW" rm -f databases/dosana.db databases/dosana.db-wal databases/dosana.db-shm
"$ADB" -s "$SERIAL" exec-in run-as "$NEW" sh -c 'cat > databases/dosana.db' < "$TMP/farmatrack.db"
if [ -s "$TMP/settings.preferences_pb" ]; then
  "$ADB" -s "$SERIAL" exec-in run-as "$NEW" sh -c 'cat > files/datastore/settings.preferences_pb' < "$TMP/settings.preferences_pb"
fi
# Solo la app puede leerlos (mkdir/cat por run-as dejan 777/666). adb shell parte los argumentos
# por espacios: sin "sh -c" con punto y coma, un comando por llamada.
"$ADB" -s "$SERIAL" shell run-as "$NEW" chmod 700 databases files files/datastore
"$ADB" -s "$SERIAL" shell run-as "$NEW" chmod 600 databases/dosana.db
if [ -s "$TMP/settings.preferences_pb" ]; then
  "$ADB" -s "$SERIAL" shell run-as "$NEW" chmod 600 files/datastore/settings.preferences_pb
fi
"$ADB" -s "$SERIAL" shell run-as "$NEW" ls -la databases files/datastore
echo "Listo: abre Dosana; Room migrará la base a la versión 4."
