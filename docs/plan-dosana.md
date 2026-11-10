# Plan: FarmaTrack → Dosana

Documento de trabajo recuperable. Se actualiza al cerrar cada bloque.
Origen: crítica completa del 2026-11-09; el usuario pidió implementarla entera y renombrar la app.

## Decisiones

- **Sin Google Play ni pagos (2026-11-10):** el usuario decidió no publicar en la tienda (pedía cuenta de organización) y dejar la app para él y para quienes les pase el APK. Se quitaron Dosana Pro, Google Play Billing y los trámites de la tienda (`docs/play-store/`, recuperable en el historial de git); todo queda disponible y la app ya no pide permiso de internet.
- **Nombre:** Dosana ("dosis" + "sana"). Sin apps ni marcas encontradas con ese nombre; "Curalia" se descartó por parecido con *Curalie* (app de salud alemana). Antes de publicar conviene buscarlo en Google Play y en el registro de marcas (INAPI / WIPO Global Brand Database).
- **Paquete:** `com.dosana.app` (el teléfono del usuario recibe sus datos copiados desde `com.farmatrack.app` por adb).
- **Base de datos:** una sola migración 3→4 con todos los cambios de esquema. `profileId` sin clave foránea (índice): el perfil 1 se crea en el post-migrate.
- **Idiomas:** inglés (respaldo), español y portugués. La UI usa `strings_*.xml` con `<plurals>`; el texto del reporte y las unidades viven en tablas Kotlin por idioma (el dominio no depende de Android).
- **Sin IA.** El código de Dosana no usa la red. La biblioteca de Google Play Billing agrega INTERNET y ACCESS_NETWORK_STATE (registro de diagnóstico de Google, `transport-backend-cct`); se mantienen para no romper la compra, y los textos ya no dicen "sin internet". `FOREGROUND_SERVICE` (de WorkManager) se quitó del manifiesto.
- **Wear OS:** fuera de alcance por ahora (necesita reloj o emulador de reloj y Google Play Services).
- **Release:** R8 + `shrinkResources`; llave de subida en `%USERPROFILE%\.dosana\` (fuera del repo y de OneDrive), para Play App Signing.

## Notas de implementación

- Gentle-AI 4.4.0 quedó compilado en `%USERPROFILE%/go/bin/gentle-ai.exe` (Go portátil en `%LOCALAPPDATA%/go-portable`). Instalarlo en Claude Code lo bloqueó el sistema por automodificación: lo debe ejecutar el usuario (`gentle-ai install --agent claude-code --scope workspace --component engram,skills,permissions`).
- Recursos: `values/` = inglés (respaldo mundial), `values-es/`, `values-pt/`. Un archivo `strings_<pantalla>.xml` por pantalla.
- Dosana Pro: producto de compra única `dosana_pro` (crear en Play Console; precio sugerido en `docs/play-store/play-console-answers.md`). En debug todo desbloqueado.
- Patrones de síntomas: los medicamentos tomados a la misma hora que explican los mismos episodios se agrupan en una línea.

## Bloques

| # | Bloque | Estado |
|---|---|---|
| 1 | Renombrar a Dosana (paquete, textos, build, docs) | hecho |
| 2 | Esquema v4: tipos de horario, dosis por horario, descenso, SOS, perfiles, síntomas 2.0, diario, mediciones | hecho |
| 3 | Dominio + pruebas: horarios flexibles, SOS fuera de adherencia, re-aviso, patrones, rangos de mediciones | hecho (29 pruebas) |
| 4 | Avisos confiables: re-aviso, seguimiento de síntomas, guía por marca, aviso de prueba en 1 min | hecho |
| 5 | Editor: tipos de horario, dosis por horario, descenso, SOS y máximo diario | hecho |
| 6 | Hoy + Historial: tira semanal, días pasados editables, calendario mensual, sección SOS | hecho |
| 7 | Salud: síntomas 2.0, diario de ánimo/energía/sueño/dolor, mediciones con rangos y gráficos, patrones, alertas | hecho |
| 8 | Perfiles / modo cuidador | hecho |
| 9 | Reporte: nuevas secciones + PDF con gráficos | hecho |
| 10 | Respaldo: exportar/importar (cifrado opcional) | hecho |
| 11 | Dosana Pro (Play Billing) + pantalla de planes | hecho (falta crear el producto en Play Console) |
| 12 | Widget de pantalla de inicio | hecho |
| 13 | Idiomas: strings.xml + inglés + portugués | hecho |
| 14 | Release: R8, firma, AAB, CI en GitHub Actions | hecho; release probado en emulador. Pendiente: pruebas instrumentadas de migración |
| 15 | Ficha de Play: textos ES/EN/PT, política de privacidad, respuestas de formularios | hecho (`docs/play-store/`); falta publicar la política en una URL pública |
| 16 | Verificación en emulador (HONOR, extremo, tablet, inglés) e instalación en el teléfono con migración de datos | hecho: emulador (migración v3→v4 verificada) y HONOR del usuario con sus datos migrados (2026-11-09) |

## Paquete visual 1 (2026-11-09)

Origen: crítica de animaciones, colores y facilidad de uso. Hecho y probado en el emulador (HONOR, extremo, tablet en inglés, sin animaciones) y en el HONOR del usuario:

- Tarjeta de adherencia: aurora animada, ola con la parte del día tomada, color de estado de ámbar a verde (HCT, contraste fijo), racha (`Adherence.streak`, compartida con Historial), cuenta regresiva y botón "Tomar"/"Tomar todas" para tomas atrasadas o que vencen en 90 min; brillo y papel picado al completar el día. "2 por tomar hoy" en vez de "— sin tomas". En oscuro usa tonos `Container`.
- Tomas: el botón se encoge a un círculo verde con ✓ que se dibuja; deslizar a la derecha toma y a la izquierda omite (vibración al cruzar el umbral).
- Avisos de Hoy en una franja compacta que se despliega (`NoticeStrip`); el de notificaciones apagadas abre desplegado.
- Figtree para títulos y cifras; cifras de ancho fijo en el porcentaje.
- Gráficos de Salud: tocar o arrastrar muestra fecha y valor con vibración suave.
- Barra inferior y riel con íconos que rebotan; pantalla de inicio (core-splashscreen) con logo animado en Android 12+ y que espera a que carguen los datos.
- "Quitar animaciones" de Android apaga el movimiento decorativo (`LocalReduceMotion`).
- Arreglos de paso: el aviso "Deshacer" se cierra a los 10 s; la tendencia del Diario ya no parte la palabra con letra grande; anillos de la semana que se llenan en cascada.

## Paquete 2 y cierre (2026-11-10, versión 3.0.0)

Hecho y probado en el emulador (HONOR, extremo, tablet en inglés) y en el HONOR del usuario:

- Sin Pro ni Google Play: todo disponible, sin permiso de internet (ver Decisiones).
- Modo simple para adultos mayores (Ajustes → Apariencia).
- Sonido propio de los avisos (selector de Android, canal versionado) y notificación con el ícono y el color de la pastilla; el aviso de prueba usa el primer medicamento.
- Logros de racha (3–100 días) con diálogo de festejo y fila de logros en Historial (`Adherence.bestStreak`); resumen semanal los domingos; leyenda de los anillos; vibraciones distintas para tomar, omitir y deshacer; mensajes de día completo variados.
- Editor: sugerencias de medicamentos frecuentes (`CommonMeds`, sin red) que completan presentación y concentración; concentraciones típicas como botones; "Más opciones" plegadas al crear.
- Widget con anillo en cinco tamaños declarados (chico, ancho, mediano, alto, más alto).
- Accesos directos del ícono: Hoy, Registrar síntoma y Mis pastillas.
- Estados vacíos ilustrados (pastillas que flotan y destellos).

