<!--
Instrucciones (no publicar este comentario):
1. Reemplaza <NOMBRE_DEL_DESARROLLADOR> por el nombre que aparece como desarrollador en Google Play,
   <CORREO_DE_CONTACTO> por tu correo de contacto y <FECHA_DE_VIGENCIA> por la fecha de publicación
   (por ejemplo «1 de diciembre de 2026» / «December 1, 2026»).
2. Publica las dos versiones en una página pública (GitHub Pages o Google Sites). No uses PDF ni
   documentos editables; la URL debe abrirse sin iniciar sesión y desde cualquier país.
3. Si cambias funciones de la app (por ejemplo, agregas otra biblioteca que use internet),
   actualiza esta política y el formulario de Seguridad de los datos al mismo tiempo.
-->

# Política de privacidad de Dosana

**Fecha de entrada en vigor:** <FECHA_DE_VIGENCIA>

**Responsable:** <NOMBRE_DEL_DESARROLLADOR>, desarrollador independiente de la app Dosana (Chile).
**Contacto:** <CORREO_DE_CONTACTO>

[English version below](#dosana-privacy-policy)

## 1. Resumen

- Dosana no tiene cuentas ni servidores. El desarrollador **no recopila, no recibe y no vende** tus datos.
- Lo que anotas en la app (medicamentos, tomas, síntomas, mediciones y diario) se guarda **solo en tu dispositivo**.
- Tus datos salen del teléfono solo cuando **tú** compartes un reporte o exportas un respaldo, o cuando la copia de seguridad de Android de tu cuenta de Google está activada (ver sección 5).
- Dosana no incluye publicidad, analítica, rastreo ni herramientas de reporte de errores.
- La única parte de la app que usa la red es la biblioteca de **Google Play Billing**, que gestiona la compra de Dosana Pro y puede enviar a Google información técnica sobre ese proceso (ver sección 6).

## 2. Qué información guarda la app en tu dispositivo

Para funcionar, Dosana guarda lo que tú ingresas:

- Medicamentos: nombre, dosis, horarios, ícono y color, stock, precio por caja y moneda.
- Registro de tomas: tomadas u omitidas, con fecha y hora.
- Síntomas: descripción, intensidad, duración, zona del cuerpo, qué ayudó y, si la agregas, una foto.
- Diario de ánimo, energía, sueño y dolor.
- Mediciones: presión arterial, glucosa, peso, pulso, temperatura y oxígeno.
- Perfiles (modo cuidador): el nombre de cada persona y su información de salud, si usas más de un perfil.
- Condiciones o diagnósticos que tú decidas anotar para el reporte.
- Preferencias de la app: idioma, tema, horarios de aviso y unidades.

Esta información es **de salud y, por lo tanto, sensible**. Se guarda en el almacenamiento privado de la app (una base de datos local y archivos de preferencias). Otras apps no pueden leerlo y el desarrollador no tiene acceso a él.

## 3. Para qué se usa

Solo para lo que ves en la app: mostrar tus tomas, enviarte recordatorios, calcular stock, gasto y cumplimiento, mostrar tendencias y patrones, y armar el reporte para tu médico. Todos los cálculos se hacen en tu dispositivo.

Dosana no usa tus datos para publicidad, perfiles de usuario ni ningún otro fin.

## 4. Lo que Dosana no hace

- No pide crear una cuenta ni iniciar sesión.
- No envía tus datos de salud a ningún servidor; el desarrollador no tiene servidores.
- No incluye publicidad, analítica, medición de uso ni reportes automáticos de errores.
- No vende, alquila ni comparte tus datos con terceros.
- No usa tu ubicación, tus contactos, tu micrófono ni tu cámara.

## 5. Cuándo tus datos salen del dispositivo

Solo en estos casos, y por decisión o configuración tuya:

1. **Compartir el reporte.** Cuando eliges compartir el reporte (WhatsApp, correo, PDF, copiar o cualquier otra app), el contenido pasa a la app que eliges. Desde ese momento lo trata esa app según su propia política de privacidad.
2. **Exportar un respaldo.** Al exportar, eliges con el selector de archivos del sistema dónde guardar el archivo (por ejemplo, Google Drive o Descargas). Si no le pones contraseña, cualquiera que tenga el archivo puede leerlo. Con Dosana Pro puedes protegerlo con una contraseña (cifrado AES-256-GCM con una clave derivada mediante PBKDF2); si olvidas la contraseña, no hay forma de recuperar el contenido. Las fotos de síntomas no se incluyen en los respaldos que exportas.
3. **Copia de seguridad de Android.** Si en tu teléfono está activada la copia de seguridad de tu cuenta de Google, Android puede copiar los datos de la app a esa cuenta para restaurarlos en otro teléfono. Esa copia la gestiona Google según tu configuración y la [Política de Privacidad de Google](https://policies.google.com/privacy); el desarrollador no tiene acceso a ella. Puedes desactivarla o borrarla desde los ajustes de copia de seguridad de Android o de tu cuenta de Google.

## 6. Compras con Google Play (Dosana Pro)

Dosana Pro se compra con el sistema de facturación de Google Play:

- El pago lo procesa **Google**. Dosana no ve ni guarda los datos de tu tarjeta ni de tu medio de pago.
- La app solo recibe de Google Play la confirmación de que la compra existe, para activar Pro en tu dispositivo.
- La biblioteca de Google Play Billing que integra la app necesita conexión a internet (por eso la app incluye los permisos de internet y de estado de la red) y Google puede registrar información técnica sobre el proceso de compra. Esa información la trata Google según la [Política de Privacidad de Google](https://policies.google.com/privacy). El código propio de Dosana no usa la red.
- Para la contabilidad, los impuestos y los reembolsos, Google pone a disposición del desarrollador datos de cada transacción (por ejemplo, número de pedido, producto, fecha, país y monto), según las condiciones de Google Play. El desarrollador los usa solo para esos fines.

## 7. Permisos que usa la app

| Permiso | Para qué |
|---|---|
| Notificaciones | Mostrar los recordatorios de tomas, avisos de stock bajo y preguntas de seguimiento. |
| Alarmas exactas | Que el recordatorio suene a la hora exacta. Lo concedes tú; si no lo das, los avisos llegan a una hora aproximada. |
| Ejecutar al iniciar el teléfono | Volver a programar los recordatorios después de reiniciar. |
| Vibración y mantener activo el dispositivo | Hacer vibrar el aviso y terminar de procesarlo aunque la pantalla esté apagada. |
| Facturación de Google Play | Comprar Dosana Pro. |
| Internet y estado de la red | Los agrega la biblioteca de Google Play Billing para las compras. El código propio de Dosana no los usa. |

Para las fotos de síntomas, Dosana usa el selector de fotos de Android: la app solo recibe la foto que tú eliges y no tiene acceso al resto de tu galería. La foto se copia al almacenamiento privado de la app.

## 8. Seguridad

Los datos quedan protegidos por el aislamiento que Android aplica a cada app. Te recomendamos usar bloqueo de pantalla en tu teléfono.

Ten en cuenta que los recordatorios y el widget pueden mostrar nombres de medicamentos en la pantalla de bloqueo y en la pantalla de inicio. Puedes ocultar el contenido de las notificaciones en la pantalla de bloqueo desde los ajustes de Android.

## 9. Conservación y eliminación

Los datos permanecen en tu dispositivo hasta que tú los borras. Puedes:

- Editar o eliminar cualquier registro dentro de la app.
- Borrar todos los datos de la app desde **Ajustes de Android → Apps → Dosana → Almacenamiento → Borrar datos** (los nombres varían según la marca del teléfono), o desinstalando la app.
- Borrar los archivos de respaldo que hayas exportado y la copia de seguridad de Android desde tu cuenta de Google.

## 10. Tus derechos

Las leyes de protección de datos, como la Ley 21.719 de Chile sobre protección de datos personales y otras leyes según tu país, te reconocen derechos como el acceso, la rectificación, la supresión, la oposición y la portabilidad de tus datos personales. Los datos de salud son datos sensibles y tienen una protección especial.

Como el desarrollador no recopila ni guarda tus datos, no tiene datos tuyos que entregar, corregir o borrar. Puedes ejercer esos derechos directamente en la app:

- **Acceso y portabilidad:** consulta tus registros en la app, genera el reporte o exporta un respaldo.
- **Rectificación:** edita cualquier registro.
- **Supresión:** elimina registros o borra los datos de la app (sección 9).
- **Oposición:** no uses la función o desactiva la copia de seguridad de Android.

Para los datos de compra que trata Google, puedes ejercer tus derechos ante Google. Si tienes dudas, escríbenos a <CORREO_DE_CONTACTO>. También puedes reclamar ante la autoridad de protección de datos de tu país (en Chile, la Agencia de Protección de Datos Personales, cuando entre en funciones).

## 11. Personas que cuidas y menores de edad

Dosana está dirigida a personas adultas y no está diseñada para niños. Si usas el modo cuidador para anotar información de otra persona (por ejemplo, un familiar o un hijo menor de edad), asegúrate de contar con su autorización o de ser su representante. Esa información también se guarda solo en tu dispositivo.

## 12. Dosana no es un dispositivo médico

Dosana registra y calcula; no diagnostica ni recomienda tratamientos. Los rangos de referencia son generales y tus metas personales las define tu médico.

## 13. Cambios a esta política

Si esta política cambia, publicaremos la nueva versión en esta misma dirección con una nueva fecha de entrada en vigor. Si el cambio es importante (por ejemplo, si la app empezara a recopilar algún dato), lo indicaremos también en las notas de la actualización de la app en Google Play.

## 14. Contacto

<NOMBRE_DEL_DESARROLLADOR> — <CORREO_DE_CONTACTO>

---

# Dosana Privacy Policy

**Effective date:** <FECHA_DE_VIGENCIA>

**Controller:** <NOMBRE_DEL_DESARROLLADOR>, independent developer of the Dosana app (Chile).
**Contact:** <CORREO_DE_CONTACTO>

## 1. Summary

- Dosana has no accounts and no servers. The developer **does not collect, receive or sell** your data.
- What you enter in the app (medications, doses, symptoms, measurements and journal) is stored **only on your device**.
- Your data leaves your phone only when **you** share a report or export a backup, or when your Google account's Android backup is turned on (see section 5).
- Dosana contains no advertising, analytics, tracking or crash-reporting tools.
- The only part of the app that uses the network is the **Google Play Billing** library, which handles the purchase of Dosana Pro and may send Google technical information about that process (see section 6).

## 2. Information the app stores on your device

To work, Dosana stores what you enter:

- Medications: name, dose, schedules, icon and color, stock, price per box and currency.
- Dose log: taken or skipped, with date and time.
- Symptoms: description, intensity, duration, body area, what helped and, if you add one, a photo.
- Journal of mood, energy, sleep and pain.
- Measurements: blood pressure, glucose, weight, heart rate, temperature and oxygen.
- Profiles (caregiver mode): each person's name and health information, if you use more than one profile.
- Conditions or diagnoses you choose to note for the report.
- App preferences: language, theme, reminder times and units.

This is **health information and therefore sensitive**. It is kept in the app's private storage (a local database and preference files). Other apps cannot read it and the developer has no access to it.

## 3. How it is used

Only for what you see in the app: showing your doses, sending reminders, calculating stock, spending and adherence, showing trends and patterns, and building the report for your doctor. All calculations happen on your device.

Dosana does not use your data for advertising, user profiling or any other purpose.

## 4. What Dosana does not do

- It does not ask you to create an account or sign in.
- It does not send your health data to any server; the developer has no servers.
- It contains no advertising, analytics, usage measurement or automatic crash reporting.
- It does not sell, rent or share your data with third parties.
- It does not use your location, contacts, microphone or camera.

## 5. When your data leaves the device

Only in these cases, by your choice or settings:

1. **Sharing the report.** When you choose to share the report (WhatsApp, email, PDF, copy or any other app), its content goes to the app you pick. From then on, that app handles it under its own privacy policy.
2. **Exporting a backup.** When exporting, you choose where to save the file with the system file picker (for example, Google Drive or Downloads). Without a password, anyone who has the file can read it. With Dosana Pro you can protect it with a password (AES-256-GCM encryption with a key derived using PBKDF2); if you forget the password, the content cannot be recovered. Symptom photos are not included in the backups you export.
3. **Android backup.** If your phone's Google account backup is turned on, Android may copy the app's data to that account so it can be restored on another phone. Google manages that copy according to your settings and the [Google Privacy Policy](https://policies.google.com/privacy); the developer has no access to it. You can turn it off or delete it from Android's or your Google account's backup settings.

## 6. Purchases through Google Play (Dosana Pro)

Dosana Pro is bought through Google Play's billing system:

- **Google** processes the payment. Dosana does not see or store your card or payment details.
- The app only receives confirmation from Google Play that the purchase exists, to unlock Pro on your device.
- The Google Play Billing library included in the app needs an internet connection (that is why the app includes the internet and network-state permissions), and Google may log technical information about the purchase flow. Google handles that information under the [Google Privacy Policy](https://policies.google.com/privacy). Dosana's own code does not use the network.
- For accounting, taxes and refunds, Google makes transaction details available to the developer (for example, order number, product, date, country and amount), under Google Play's terms. The developer uses them only for those purposes.

## 7. Permissions the app uses

| Permission | Purpose |
|---|---|
| Notifications | Show dose reminders, low-stock alerts and follow-up questions. |
| Exact alarms | Make the reminder ring at the exact time. You grant it; without it, reminders arrive at an approximate time. |
| Run at startup | Reschedule reminders after the phone restarts. |
| Vibration and keep device awake | Vibrate for the reminder and finish handling it while the screen is off. |
| Google Play billing | Buy Dosana Pro. |
| Internet and network state | Added by the Google Play Billing library for purchases. Dosana's own code does not use them. |

For symptom photos, Dosana uses the Android photo picker: the app only receives the photo you choose and has no access to the rest of your gallery. The photo is copied to the app's private storage.

## 8. Security

Your data is protected by the isolation Android applies to each app. We recommend using a screen lock on your phone.

Note that reminders and the widget may show medication names on the lock screen and home screen. You can hide notification content on the lock screen in Android's settings.

## 9. Retention and deletion

Data stays on your device until you delete it. You can:

- Edit or delete any record in the app.
- Delete all app data from **Android Settings → Apps → Dosana → Storage → Clear data** (names vary by phone brand), or by uninstalling the app.
- Delete any backup files you exported, and the Android backup from your Google account.

## 10. Your rights

Data protection laws, such as Chile's personal data protection Law 21.719 and other laws depending on your country, give you rights such as access, rectification, erasure, objection and portability of your personal data. Health data is sensitive data and receives special protection.

Because the developer does not collect or store your data, it holds no data about you to provide, correct or delete. You can exercise those rights directly in the app:

- **Access and portability:** view your records in the app, generate the report or export a backup.
- **Rectification:** edit any record.
- **Erasure:** delete records or clear the app's data (section 9).
- **Objection:** don't use the feature, or turn off Android backup.

For purchase data handled by Google, you can exercise your rights with Google. If you have questions, write to <CORREO_DE_CONTACTO>. You may also complain to the data protection authority in your country (in Chile, the Personal Data Protection Agency, once it begins operating).

## 11. People you care for and minors

Dosana is intended for adults and is not designed for children. If you use caregiver mode to record another person's information (for example, a relative or a minor child), make sure you have their permission or are their legal representative. That information is also stored only on your device.

## 12. Dosana is not a medical device

Dosana records and calculates; it does not diagnose or recommend treatment. Reference ranges are general, and your doctor sets your personal targets.

## 13. Changes to this policy

If this policy changes, we will publish the new version at this same address with a new effective date. If the change is significant (for example, if the app were to start collecting any data), we will also say so in the app update notes on Google Play.

## 14. Contact

<NOMBRE_DEL_DESARROLLADOR> — <CORREO_DE_CONTACTO>
