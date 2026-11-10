# Dosana

App Android para gestionar medicamentos, seguir tratamientos y la salud de una o varias personas: recordatorios a la hora exacta con re-avisos, horarios flexibles, historial, inventario con alertas y gasto mensual, registro de síntomas, diario y mediciones, y un reporte claro para el médico. En inglés, español y portugués. Antes se llamaba FarmaTrack.

## Funciones

| Pestaña | Qué hace |
|---|---|
| **Hoy** | Franja semanal para revisar o completar días anteriores, tomas agrupadas en Mañana / Tarde / Noche, tarjeta de adherencia viva (fondo que se mueve, ola que sube con las tomas, color de ámbar a verde, racha y cuenta regresiva a la próxima toma con botón "Tomar"), "Tomar" con un toque (el botón se vuelve ✓, vibración y Deshacer) o deslizando la toma (derecha toma, izquierda omite), "Tomar todas", estados *Atrasada* y *Perdida*, medicamentos según necesidad (SOS) con máximo diario y los avisos (permisos, stock, batería) juntos en una franja compacta. |
| **Historial** | Calendario mensual con el cumplimiento de cada día, racha actual y edición de días pasados. |
| **Pastillas** | Stock en casa, días que alcanza y fecha estimada de término, precio y unidades por caja, gasto mensual, reponer por cajas o conteo exacto. Los SOS estiman su consumo con el historial real. |
| **Salud** | *Síntomas* con intensidad 0–10, zona del cuerpo, duración, alivio, foto y seguimiento a las 3 h para los moderados o severos; avisos de síntomas de alarma con números de emergencia del país (y enlace a farmacovigilancia del ISP en Chile). *Diario* de ánimo, energía, sueño y dolor. *Mediciones* de presión, glucosa, peso, temperatura, saturación y pulso con rangos de referencia y gráficos. *Patrones*: síntomas que aparecen tras una toma, tendencias y duración. |
| **Doctor** | Ficha clínica del periodo que elijas (7 días a 1 año o fechas libres): tratamiento, adherencia y su evolución, SOS, síntomas, diario, mediciones, patrones y stock. Se comparte por WhatsApp, correo, texto o **PDF con gráficos**. |

**Horarios:** todos los días, días de la semana, cada N días, ciclos (p. ej. 21 días sí y 7 no), según necesidad con máximo diario, dosis distinta por horario y reducción gradual por etapas (p. ej. corticoides).

**Recordatorios fiables:** una alarma exacta para la próxima toma, re-aviso configurable (cada 5–30 min, hasta 3 veces), Tomada / Posponer / Omitir desde la notificación, aviso de prueba de punta a punta y una guía por marca (HONOR, Huawei, Xiaomi, Samsung, OPPO, vivo, OnePlus…) para que el ahorro de batería no los bloquee.

**Cuidador:** varios perfiles (p. ej. "Mamá", "Papá"), cada uno con sus medicamentos, historial, salud y ficha; el aviso indica de quién es la toma.

**Respaldo:** exportar e importar todos los datos en un archivo, opcionalmente cifrado con contraseña (AES-GCM, clave PBKDF2).

**Widget:** varios tamaños (anillo del día; próxima toma; hasta tres tomas con el ícono de cada pastilla y botón para registrarlas).

**Modo simple** (Ajustes → Apariencia): letra y botones grandes, solo las tomas del día y un gran botón TOMAR, pensado para adultos mayores. Solo deja registrar tomas atrasadas o que vencen pronto, y para salir hay que mantener presionado «Salir».

**Más detalles:** sonido propio para los avisos (Ajustes → Recordatorios), notificación con el ícono y el color de la pastilla, accesos directos al mantener presionado el ícono (Hoy, Registrar síntoma, Mis pastillas), logros de racha (3 a 100 días) con su celebración, resumen de la semana los domingos, sugerencias de nombres comunes y concentraciones al crear un medicamento, y estados vacíos ilustrados.

**Sin pagos ni tienda:** todo está disponible, sin anuncios ni cuentas. Se reparte como APK (ver *Abrir y ejecutar*).

**Personalización:** 19 íconos de pastillas (o el automático según la presentación) y color por medicamento, modo Sistema / Claro / Oscuro, 8 paletas más Material You, negro puro para OLED, idioma por app, unidades (mg/dL o mmol/L, kg o lb, °C o °F) y 15 monedas.

**Todas las pantallas:** del teléfono más angosto con letra grande a tablets y plegables (riel lateral desde 600 dp), sin palabras partidas.

**Diseño y movimiento:** títulos y cifras en Figtree (cifras de ancho fijo), pantalla de inicio con el logo animado, íconos de la barra que rebotan al elegirlos, gráficos que se dibujan y se recorren con el dedo (valor de cada punto con vibración suave). Con "Quitar animaciones" de Android, el movimiento decorativo se apaga.

## Abrir y ejecutar

1. Abre esta carpeta en **Android Studio** (usa su JDK 21 integrado).
2. Ejecuta la configuración `app` en un teléfono o emulador con Android 8.0 (API 26) o superior.

Desde la terminal (Git Bash):

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
./gradlew installDebug          # instala en el dispositivo conectado
./gradlew testDebugUnitTest     # pruebas unitarias
./gradlew assembleRelease       # APK firmado para usar y compartir
```

Las salidas de build van a `%LOCALAPPDATA%\dosana-build` (clave `dosana.buildRoot` en `local.properties`) para que OneDrive no las sincronice.

**Compartir la app:** el APK firmado queda en `%LOCALAPPDATA%\dosana-build\app\outputs\apk\release\app-release.apk`. Se envía por WhatsApp, Drive o cable; al abrirlo, Android pide permitir "instalar apps desconocidas" y Play Protect puede advertir que es una app desconocida ("Más detalles" → "Instalar de todas formas"). Las versiones nuevas se instalan encima sin perder datos solo si llevan un `versionCode` mayor y la misma llave, que vive fuera del repositorio en `%USERPROFILE%\.dosana\` (`dosana-upload.jks` + `keystore.properties`): guarda una copia segura, porque sin ella habría que desinstalar para actualizar.

## Privacidad

Los datos de salud viven solo en el teléfono (Room/SQLite y DataStore). Dosana no tiene servidores, cuentas, anuncios, analítica ni compras, y no pide permiso de internet: la información sale únicamente cuando compartes el reporte o exportas un respaldo. El texto de privacidad está en la app (Ajustes → Privacidad). La app registra y calcula; no reemplaza la indicación médica.

## Arquitectura

```
app/src/main/kotlin/com/dosana/app/
  DosanaApp.kt, AppContainer.kt   arranque e inyección de dependencias manual
  domain/        lógica pura y probada: horarios, re-avisos, stock, adherencia, salud, formatos, reporte, textos
  data/db/       Room: Profile, Medication, DoseLog, SideEffect, CheckIn, Measurement
  data/          TreatmentService, ProfileService, HealthService, BackupService/Codec, SampleData
  data/prefs/    DataStore: perfil activo, recordatorios, tema, unidades, moneda
  notifications/ ReminderScheduler (AlarmManager), Notifier, receptores
  widget/        widget Glance
  ui/            Compose + Material 3: today, history, pills, medication, health, doctor, settings,
                 reminders (guía de batería), profiles, onboarding
```

- **Stack:** Kotlin 2.4 · AGP 9.3 · Gradle 9.8 · Compose + Material 3 · Navigation con rutas tipadas · Room + KSP · DataStore · MaterialKolor · Glance · kotlinx-serialization.
- **Base de datos:** versión 4. 1→2 borra la tabla del antiguo chat con IA; 2→3 agrega el ícono; 3→4 agrega perfiles, horarios flexibles, síntomas 2.0, diario y mediciones. Todas conservan los datos.
- **Textos:** `res/values*/strings_<pantalla>.xml` (inglés por defecto, `-es`, `-pt`); los del dominio y el reporte, en `domain/Labels.kt` y `Report.kt`.
- **Release:** R8 + reducción de recursos (APK de ~3,7 MB). CI en `.github/workflows/ci.yml`.
- **Datos de ejemplo:** en builds de depuración, *Ajustes → Datos → Cargar datos de ejemplo*.

## Pendientes sugeridos

- Pruebas instrumentadas de migración de Room y de la UI en dispositivo.
- Versión para Wear OS y recordatorios en el reloj.
- Foto de la caja como ícono del medicamento.
