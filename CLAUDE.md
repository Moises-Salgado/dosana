# Dosana

App Android (Kotlin + Compose) de gestión de medicamentos (antes FarmaTrack, paquete `com.dosana.app`): tomas del día con horarios flexibles, historial, inventario y gasto, Salud (síntomas, diario, mediciones, patrones), reporte médico con PDF, perfiles de cuidador, respaldo y widget. Sin IA, sin compras y sin Google Play: se reparte como APK. Detalle funcional en [README.md](README.md); plan y decisiones en [docs/plan-dosana.md](docs/plan-dosana.md).

## Comandos

Gradle necesita JDK 21: `export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"`.

- Pruebas: `./gradlew testDebugUnitTest`
- APK debug: `./gradlew assembleDebug` → `%LOCALAPPDATA%\dosana-build\app\outputs\apk\debug\` (carpeta definida por `dosana.buildRoot` en `local.properties`; sin esa clave, `app/build`)
- Instalar: `./gradlew installDebug`
- APK para usar y compartir: `./gradlew assembleRelease` → `...\dosana-build\app\outputs\apk\release\app-release.apk`. Firma con la llave de `keystore.properties` (raíz, ignorado) o `%USERPROFILE%\.dosana\keystore.properties`; sin ella sale sin firmar. Para que una versión nueva se instale encima sin perder datos: `versionCode` mayor y siempre la misma llave. R8 y `shrinkResources` activos (guardar `mapping.txt` de cada versión para leer errores).
- CI: `.github/workflows/ci.yml` (pruebas, lint y release sin firmar).

## Reglas del proyecto

- La lógica de cálculo vive en `domain/` (sin Android) y lleva pruebas en `app/src/test`.
- Todo cambio de tomas o stock pasa por `TreatmentService`, que llama a `ReminderScheduler.reconcile()` (idempotente: una alarma pendiente para tomas, otra para seguimiento de síntomas). `ReminderPlan` calcula avisos y re-avisos de forma determinista.
- El stock solo baja al confirmar una toma. Las cantidades admiten fracciones (`Double`, redondeo a centésimas).
- Los precios se guardan en centésimas, sea cual sea la moneda (`MoneyFormat`).
- Privacidad: Dosana no tiene permiso de internet (el manifiesto quita INTERNET y ACCESS_NETWORK_STATE aunque una biblioteca los pida); los datos solo salen cuando el usuario comparte el reporte o exporta un respaldo. No agregar analítica, anuncios, compras ni SDK que usen la red.
- Todo dato pertenece a un perfil (`profileId`); las pantallas leen el perfil activo de `SettingsRepository`.
- Un cambio de entidades de Room sube la versión de `AppDatabase` y agrega su migración (los esquemas se exportan en `app/schemas`). Versión actual: 4.
- No hay funciones de pago: todo está disponible para todos.
- Textos de UI en `res/values*/strings_<pantalla>.xml`: inglés en `values/` (respaldo mundial), español en `values-es/`, portugués en `values-pt/`. Cantidades con `<plurals>`, nunca "(s)". Textos del dominio y del reporte en tablas de Kotlin (`domain/Labels.kt`, `Report.kt`) según `Lang.current()`.
- Código e identificadores en inglés.

## Diseño y movimiento

- Títulos y cifras usan Figtree (`res/font`, un archivo por peso: algunos teléfonos ignoran los pesos de una fuente variable); cuerpo y etiquetas, la fuente del sistema. Cifras que se animan: `fontFeatureSettings = "tnum"`.
- Todo movimiento decorativo continuo (fondos, olas, brillos, papel picado) se apaga con `AppTheme.reduceMotion` ("Quitar animaciones" de Android).
- Colores con significado fijo: verde = tomada, ámbar = pendiente o advertencia, rojo = atrasada o error (`AppTheme.status`). En oscuro, superficies de color con tonos `*Container`, nunca el `primary` claro de fondo.
- Los avisos de Hoy van en `NoticeStrip` (una franja que se despliega), no en tarjetas sueltas.
- Modo simple (`AppSettings.simpleMode`, `ui/simple/`): reutiliza `TodayViewModel`; solo deja registrar tomas atrasadas o que vencen en 90 min. Lo nuevo de Hoy que importe a un adulto mayor debe pensarse también ahí.
- El sonido de las tomas vive en el canal de Android: al cambiarlo, `Notifier.setDoseSound` crea un canal nuevo (`dose_reminders_N`) y borra el anterior. Usar siempre `notifier.doseChannel`, nunca el id fijo.
- Widget (Glance, `SizeMode.Responsive`): `LocalSize` es el tamaño declarado elegido, no el real; textos con `maxLines = 1` para que no se partan palabras.

## Diseño adaptable (obligatorio)

- Ninguna palabra debe partirse. Etiquetas cortas en botones, selectores y estados: `FitText` o `maxLines = 1`. Grupos de chips o estados que pueden no caber: `FlowRow`.
- No usar `SegmentedButton` (sus etiquetas se parten en pantallas angostas): usar `ChoiceSegments`.
- Si dos elementos comparten fila y uno tiene ancho fijo (botón), prever la versión apilada con `BoxWithConstraints` (umbral dividido por `fontScale`).
- Probar en el emulador con `wm size 1264x2736` + `wm density 560` (HONOR 400 del usuario), con `wm size 1080x2400` + `wm density 540` + `font_scale 1.3` (caso extremo), y con 2560x1600 a 320 dpi (tablet, riel lateral), en español y al menos una vez en inglés (textos más largos en portugués). El procedimiento completo (instalar en el teléfono, capturas, navegación por texto, base de datos) está en la skill `.claude/skills/probar-dosana`.
