# Dosana

App Android (Kotlin + Compose) de gestión de medicamentos (antes FarmaTrack, paquete `com.dosana.app`): tomas del día con horarios flexibles, historial, inventario y gasto, Salud (síntomas, diario, mediciones, patrones), reporte médico con PDF, perfiles de cuidador, respaldo, widget y Dosana Pro. Sin IA. Detalle funcional en [README.md](README.md); plan y decisiones en [docs/plan-dosana.md](docs/plan-dosana.md); ficha y trámites de Google Play en [docs/play-store/](docs/play-store/).

## Comandos

Gradle necesita JDK 21: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.

- Pruebas: `./gradlew testDebugUnitTest`
- APK debug: `./gradlew assembleDebug` → `%LOCALAPPDATA%\dosana-build\app\outputs\apk\debug\` (carpeta definida por `dosana.buildRoot` en `local.properties`; sin esa clave, `app/build`)
- Instalar: `./gradlew installDebug`
- Google Play: `./gradlew bundleRelease` → `...\dosana-build\app\outputs\bundle\release\app-release.aab`. Firma con la llave de subida definida en `keystore.properties` (raíz, ignorado) o `%USERPROFILE%\.dosana\keystore.properties`; sin ella el release sale sin firmar. R8 y `shrinkResources` activos: subir también `mapping.txt`.
- APK para pasar a otras personas (fuera de Google Play): `./gradlew assembleShare` → `...\dosana-build\app\outputs\apk\share\app-share.apk`. Igual al release, firmado con la misma llave y con Pro desbloqueado (`BuildConfig.UNLOCK_PRO`). Para actualizar sin perder datos, subir `versionCode` y firmar siempre con la misma llave.
- CI: `.github/workflows/ci.yml` (pruebas, lint y release sin firmar).

## Reglas del proyecto

- La lógica de cálculo vive en `domain/` (sin Android) y lleva pruebas en `app/src/test`.
- Todo cambio de tomas o stock pasa por `TreatmentService`, que llama a `ReminderScheduler.reconcile()` (idempotente: una alarma pendiente para tomas, otra para seguimiento de síntomas). `ReminderPlan` calcula avisos y re-avisos de forma determinista.
- El stock solo baja al confirmar una toma. Las cantidades admiten fracciones (`Double`, redondeo a centésimas).
- Los precios se guardan en centésimas, sea cual sea la moneda (`MoneyFormat`).
- Privacidad: el código de Dosana nunca usa la red; los datos solo salen cuando el usuario comparte el reporte o exporta un respaldo. INTERNET y ACCESS_NETWORK_STATE los agrega Google Play Billing: no afirmar "sin internet" en textos ni en la ficha. No agregar analítica, anuncios ni SDK que envíen datos.
- Todo dato pertenece a un perfil (`profileId`); las pantallas leen el perfil activo de `SettingsRepository`.
- Un cambio de entidades de Room sube la versión de `AppDatabase` y agrega su migración (los esquemas se exportan en `app/schemas`). Versión actual: 4.
- Funciones Pro: `ProRepository.has(ProFeature.X)`; en debug todo está desbloqueado.
- Textos de UI en `res/values*/strings_<pantalla>.xml`: inglés en `values/` (respaldo mundial), español en `values-es/`, portugués en `values-pt/`. Cantidades con `<plurals>`, nunca "(s)". Textos del dominio y del reporte en tablas de Kotlin (`domain/Labels.kt`, `Report.kt`) según `Lang.current()`.
- Código e identificadores en inglés.

## Diseño y movimiento

- Títulos y cifras usan Figtree (`res/font`, un archivo por peso: algunos teléfonos ignoran los pesos de una fuente variable); cuerpo y etiquetas, la fuente del sistema. Cifras que se animan: `fontFeatureSettings = "tnum"`.
- Todo movimiento decorativo continuo (fondos, olas, brillos, papel picado) se apaga con `AppTheme.reduceMotion` ("Quitar animaciones" de Android).
- Colores con significado fijo: verde = tomada, ámbar = pendiente o advertencia, rojo = atrasada o error (`AppTheme.status`). En oscuro, superficies de color con tonos `*Container`, nunca el `primary` claro de fondo.
- Los avisos de Hoy van en `NoticeStrip` (una franja que se despliega), no en tarjetas sueltas.

## Diseño adaptable (obligatorio)

- Ninguna palabra debe partirse. Etiquetas cortas en botones, selectores y estados: `FitText` o `maxLines = 1`. Grupos de chips o estados que pueden no caber: `FlowRow`.
- No usar `SegmentedButton` (sus etiquetas se parten en pantallas angostas): usar `ChoiceSegments`.
- Si dos elementos comparten fila y uno tiene ancho fijo (botón), prever la versión apilada con `BoxWithConstraints` (umbral dividido por `fontScale`).
- Probar en el emulador con `wm size 1264x2736` + `wm density 560` (HONOR 400 del usuario), con `wm size 1080x2400` + `wm density 540` + `font_scale 1.3` (caso extremo), y con 2560x1600 a 320 dpi (tablet, riel lateral), en español y al menos una vez en inglés (textos más largos en portugués). El procedimiento completo (instalar en el teléfono, capturas, navegación por texto, base de datos) está en la skill `.claude/skills/probar-dosana`.
