# FarmaTrack

App Android para gestionar medicamentos, controlar tratamientos y seguir la salud del paciente: recordatorios a la hora exacta, inventario con alertas y gasto mensual, bitácora de efectos secundarios y reporte para el médico. Funciona sin internet.

## Funciones

| Pestaña | Qué hace |
|---|---|
| **Hoy** | Tomas del día agrupadas en Mañana (05–12), Tarde (12–19) y Noche (19–05). Barra y porcentaje de adherencia, "Tomar" con un toque (con Deshacer), omitir, estado *Atrasada*, próxima toma y alertas de stock. |
| **Pastillas** | Stock en casa, días que alcanza y fecha estimada de término, alerta configurable (p. ej. ≤ 7 días), precio y unidades por caja, gasto mensual proyectado, reponer con +1/+2/+3 cajas, cantidad personalizada o conteo exacto. |
| **Efectos** | Diario de síntomas con severidad (Leve / Moderado / Severo), medicamento asociado, hora y notas. Resumen de los últimos 30 días. |
| **Doctor** | Ficha clínica de 2, 4 u 8 semanas: tratamiento activo, adherencia global, semanal y por medicamento, efectos reportados y observaciones de stock. Se comparte por WhatsApp (directo al médico si registras su número), correo, copiar, PDF o cualquier app. |

**Recordatorios:** una única alarma exacta (la próxima toma) que se recalcula al abrir la app, al editar el tratamiento, al registrar una toma y tras reiniciar o cambiar la hora del teléfono. La notificación trae **Tomada**, **Posponer 10 min** y **Omitir**; marcar "Tomada" descuenta el stock. Si Android no permite alarmas exactas, la app avisa y usa una alarma inexacta como respaldo.

## Abrir y ejecutar

1. Abre esta carpeta en **Android Studio** (usa su JDK 21 integrado).
2. Ejecuta la configuración `app` en un teléfono o emulador con Android 8.0 (API 26) o superior.

Desde la terminal (Git Bash):

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
./gradlew installDebug          # instala en el dispositivo conectado
./gradlew testDebugUnitTest     # 13 pruebas unitarias
```

Las salidas de build van a `%LOCALAPPDATA%\farmatrack-build` (clave `farmatrack.buildRoot` en `local.properties`) para que OneDrive no las sincronice.

## Privacidad

Todos los datos de salud viven solo en el teléfono (Room/SQLite y DataStore). La app no tiene permiso de internet: la información sale del teléfono únicamente cuando tú compartes el reporte por WhatsApp, correo u otra app. La app registra y calcula; no reemplaza la indicación médica.

## Arquitectura

```
app/src/main/kotlin/com/farmatrack/app/
  FarmaTrackApp.kt, AppContainer.kt   arranque e inyección de dependencias manual
  domain/        lógica pura y probada: horarios, stock, adherencia, formatos, reporte
  data/db/       Room: Medication, DoseLog, SideEffect
  data/          TreatmentService (tomas y stock en transacción), SampleData
  data/prefs/    DataStore: perfil del paciente, moneda y tema
  notifications/ ReminderScheduler (AlarmManager), Notifier, receivers
  ui/            Compose + Material 3: today, pills, medication, effects, doctor, settings
```

- **Stack:** Kotlin 2.4 · AGP 9.3 · Gradle 9.8 · Jetpack Compose + Material 3 (con opción Material You) · Navigation con rutas tipadas · Room + KSP · DataStore.
- **Base de datos:** versión 2. La migración 1→2 borra la tabla del antiguo chat con IA y conserva medicamentos, tomas y efectos.
- **Dinero:** los precios se guardan en centésimas, sea cual sea la moneda; cambiar la moneda en Ajustes no altera los montos.
- **Datos de ejemplo:** en builds de depuración, *Ajustes → Datos → Cargar datos de ejemplo* (precios ilustrativos).

## Pendientes sugeridos

- Pasar los textos a `strings.xml` si se quiere traducir la app.
- Activar R8 en el build release (hoy se compila sin minificar) y probarlo en un dispositivo.
- Widget de pantalla de inicio con la próxima toma, y exportación o respaldo cifrado de los datos.
