# FarmaTrack

App Android (Kotlin + Compose) de gestión de medicamentos: tomas del día, inventario y gasto, efectos secundarios y reporte médico. Sin internet ni IA. Detalle funcional en [README.md](README.md).

## Comandos

Gradle necesita JDK 21: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.

- Pruebas: `./gradlew testDebugUnitTest`
- APK debug: `./gradlew assembleDebug` → `%LOCALAPPDATA%\farmatrack-build\app\outputs\apk\debug\`
- Instalar: `./gradlew installDebug`

## Reglas del proyecto

- La lógica de cálculo vive en `domain/` (sin Android) y lleva pruebas en `app/src/test`.
- Todo cambio de tomas o stock pasa por `TreatmentService`, que llama a `ReminderScheduler.reconcile()` (idempotente, una sola alarma pendiente).
- El stock solo baja al confirmar una toma. Las cantidades admiten fracciones (`Double`, redondeo a centésimas).
- Los precios se guardan en centésimas, sea cual sea la moneda (`MoneyFormat`).
- La app no pide permiso de internet: los datos solo salen cuando el usuario comparte el reporte.
- Un cambio de entidades de Room sube la versión de `AppDatabase` y agrega su migración (los esquemas se exportan en `app/schemas`).
- UI en español; código e identificadores en inglés.
