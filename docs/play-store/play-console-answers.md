# Respuestas para Play Console: Dosana

Casi todos estos formularios están en **Play Console → (tu app) → Política → Contenido de la app** (*Policy → App content*). Los nombres exactos de los menús pueden cambiar un poco; si Play Console está en inglés, al lado de cada respuesta va el texto en inglés.

Regla general: responde siempre lo que la app hace de verdad. Una declaración falsa puede terminar en el rechazo o la eliminación de la app.

Datos de referencia:

- Paquete: `com.dosana.app`
- Permisos de la app: notificaciones (`POST_NOTIFICATIONS`), alarmas exactas (`SCHEDULE_EXACT_ALARM`), inicio del teléfono (`RECEIVE_BOOT_COMPLETED`), vibración (`VIBRATE`), mantener activo (`WAKE_LOCK`, de WorkManager), facturación (`com.android.vending.BILLING`), internet (`INTERNET`) y estado de la red (`ACCESS_NETWORK_STATE`). Los dos últimos los agrega la biblioteca de Google Play Billing 8.3.0, no el código de Dosana.
- No usa: ubicación, cámara, micrófono, contactos, almacenamiento (las fotos se eligen con el selector de fotos del sistema), Health Connect, servicio en primer plano ni ID de publicidad.

---

## 1. Política de privacidad (*Privacy policy*)

Pega la URL pública donde publicaste [privacy-policy.md](privacy-policy.md) (ver [release-checklist.md](release-checklist.md), paso 9). Debe abrirse sin iniciar sesión, no puede ser un PDF y debe ser la misma política a la que lleva el enlace dentro de la app.

## 2. Acceso a la app (*App access*)

- Respuesta: **Toda la funcionalidad está disponible sin acceso especial** (*All functionality is available without special access*).
- Motivo: Dosana no tiene inicio de sesión ni cuentas. Las funciones Pro se desbloquean con una compra, y eso no cuenta como acceso restringido.

## 3. Anuncios (*Ads*)

- Respuesta: **No, mi app no contiene anuncios** (*No, my app does not contain ads*).

## 4. ID de publicidad (*Advertising ID*)

- Respuesta: **No** usa el ID de publicidad.
- Si Play Console avisa que el archivo de la app incluye el permiso `com.google.android.gms.permission.AD_ID`, no respondas «No» sin revisarlo: avísale a quien programa la app para quitarlo.

## 5. Clasificación del contenido (*Content rating*)

Es un cuestionario (IARC). Pistas:

- Correo de contacto: el mismo de la ficha.
- Categoría: **Todos los demás tipos de apps** (*All Other App Types*). No es un juego, una red social ni una app de noticias.
- Violencia, miedo, sexualidad, lenguaje grosero, apuestas: **No** a todo.
- Drogas, alcohol o tabaco: **No**. La app registra los medicamentos del propio usuario; no muestra ni promueve consumo de drogas, alcohol ni tabaco.
- ¿Los usuarios pueden interactuar o intercambiar contenido entre ellos dentro de la app? **No**. No hay chat ni publicaciones; compartir el reporte usa otras apps (WhatsApp, correo).
- ¿Comparte la ubicación del usuario? **No**.
- ¿Permite comprar productos digitales? **Sí** (Dosana Pro).
- ¿Es un navegador web o buscador? **No**.

Resultado esperado: la clasificación más baja (por ejemplo «Para todos» / PEGI 3). Si sale otra, revisa las respuestas.

## 6. Público objetivo y contenido (*Target audience and content*)

- Grupos de edad: marca **solo «18 años o más»** (*18 and over*).
- ¿La app podría atraer a niños sin querer? **No**. Es una herramienta de salud para adultos, sin personajes, juegos ni dibujos infantiles.
- Motivo: maneja datos de salud y está pensada para adultos que gestionan sus medicamentos o los de quienes cuidan. Marcar edades de niños activaría las reglas de la Política de familias, que no aplican aquí.

## 7. Seguridad de los datos (*Data safety*)

### Paso previo obligatorio: revisar la biblioteca de Google Play Billing

Dosana no recopila datos, pero la app incluye una biblioteca de Google (**Google Play Billing Library 8.3.0**, `com.android.billingclient:billing`). Esa biblioteca agrega los permisos de internet y usa la red para registrar diagnósticos del proceso de compra. Google exige declarar los datos que recopilen las bibliotecas incluidas en la app, no solo los del código propio.

Antes de llenar el formulario:

1. Abre el **Índice de SDK de Google Play** (*Google Play SDK Index*, https://play.google.com/sdks) y busca «Google Play Billing Library».
2. Busca la sección de orientación para la Seguridad de los datos (*Data safety guidance*). Revisa también si Play Console muestra avisos sobre SDK en la página del formulario o en **Explorador de app bundles**.
3. Anota qué tipos de datos dice Google que recopila la biblioteca, para qué y si son efímeros.

Esto no lo pudimos confirmar con una fuente oficial al preparar este documento. Es lo único que debes verificar tú.

### Caso A: Google indica que la biblioteca no requiere declarar nada

| Pregunta | Respuesta |
|---|---|
| ¿Tu app recopila o comparte alguno de los tipos de datos del usuario requeridos? (*Does your app collect or share any of the required user data types?*) | **No** |

Con «No», el formulario no pregunta por cifrado en tránsito ni por eliminación de datos. Solo confirma y guarda.

### Caso B: Google indica que la biblioteca recopila algún dato

| Pregunta | Respuesta |
|---|---|
| ¿Tu app recopila o comparte datos del usuario requeridos? | **Sí** |
| ¿Todos los datos recopilados se cifran en tránsito? (*encrypted in transit*) | Lo que indique la guía de Google para la biblioteca (lo esperable es **Sí**, porque la envía Google por una conexión segura). |
| ¿Ofreces una forma de pedir que se borren los datos? | **No**, salvo que Google diga otra cosa: el desarrollador no recibe esos datos y no puede borrarlos. Dosana no tiene cuentas, así que no aplica la obligación de borrar cuentas. |
| Tipos de datos | Marca **solo** los que Google lista para la biblioteca, con los mismos fines (por ejemplo «Funcionalidad de la app» o «Análisis») y la misma indicación de efímero, obligatorio u opcional. |
| ¿Se comparten con terceros? | Lo que diga la guía de Google. |

En ambos casos, la política de privacidad ya explica que el desarrollador no recopila datos y que la parte de compras la trata Google.

### Lo que NO se declara, y por qué

- **Datos de salud, medicamentos, fotos y diario:** se procesan solo en el dispositivo. Google define «recopilar» como enviar datos fuera del dispositivo desde la app, y Dosana no lo hace.
- **Compartir el reporte o exportar un respaldo:** los inicia el usuario con una acción explícita que espera (elegir WhatsApp, correo o dónde guardar). Google excluye estas transferencias.
- **Datos de pago:** los trata el sistema de facturación de Google Play y la app nunca accede a ellos. Google excluye este caso.
- **Copia de seguridad automática de Android:** la hace el sistema con la cuenta de Google del usuario, según su configuración; Dosana no envía nada. La guía de Google no la menciona; no la declaramos como recopilación, pero sí la explicamos en la política de privacidad.

Otras preguntas del formulario:

- ¿Revisión de seguridad independiente (MASA)? **No**.

## 8. Declaración de apps de salud (*Health apps*)

Ruta: **Política → Contenido de la app → Apps de salud** (*Health apps*). Es obligatoria aunque la app esté solo en pruebas.

Marca estas tres:

| Categoría (*en inglés*) | Por qué |
|---|---|
| **Gestión de medicamentos y tratamientos** (*Medication and Treatment Management*) | Es la función principal: horarios, recordatorios, registro de tomas, cumplimiento y stock. |
| **Gestión de enfermedades y afecciones** (*Diseases and Conditions Management*) | La app registra síntomas y mediciones (presión arterial, glucosa, temperatura, oxígeno) que se usan para seguir afecciones como la diabetes o la hipertensión. |
| **Servicios y gestión sanitaria** (*Healthcare Services and Management*) | Incluye la gestión de registros de salud y el cuidado de otras personas: reporte para el médico y modo cuidador. |

No marques:

- **Apps de dispositivos médicos** (*Medical Device Apps*): Dosana no es un dispositivo médico regulado; registra y calcula, no diagnostica.
- **Soporte para decisiones clínicas** (*Clinical Decision Support*): no está dirigida a profesionales ni calcula dosis; las dosis las ingresa el usuario.
- **Emergencias y primeros auxilios** (*Emergency and First Aid*): la app solo sugiere buscar atención urgente y muestra el número de emergencias; no da instrucciones de primeros auxilios.
- **Salud mental y conductual**, **Gestión del sueño**, **Actividad física**, **Nutrición y control de peso**: el diario y las mediciones sirven al seguimiento de salud, no son funciones dedicadas a esos temas.
- **Investigación** (*Health subjects research*): no aplica.

Si el formulario pregunta por Health Connect: **No** lo usa.

Requisito relacionado: la descripción de la ficha debe decir que la app no es un dispositivo médico y recomendar consultar a un profesional. Ya está en [listing.md](listing.md).

## 9. Otras declaraciones que Play Console pide a todas las apps

- **Funciones financieras** (*Financial features*): **Mi app no ofrece funciones financieras**. Anotar el precio de los medicamentos no es un servicio financiero.
- **Apps gubernamentales** (*Government apps*): **No**.
- **Apps de noticias** (*News apps*): **No**.
- Si aparece alguna otra declaración no listada aquí, responde según lo que hace la app y anótala en este archivo.

## 10. Permisos sensibles: alarmas exactas

Dosana usa `SCHEDULE_EXACT_ALARM`, que el usuario concede en los ajustes del teléfono; si no lo concede, la app usa avisos aproximados. **No** usa `USE_EXACT_ALARM`, que Google restringe a apps de alarma y calendario. Normalmente este permiso no requiere formulario, pero si Play Console o un revisor pide justificarlo, usa este texto:

**Español:**

```text
Dosana es una app de recordatorios de medicamentos. El usuario elige la hora de cada toma y la app usa alarmas exactas para avisarle a esa hora, repetir el aviso cada pocos minutos si no registra la toma y ofrecer «Posponer» desde la notificación. Un aviso que llega con minutos u horas de retraso puede hacer que la persona tome su medicamento tarde o lo olvide. El permiso lo concede el usuario y, si no lo da, la app usa avisos aproximados. Solo se programa una alarma pendiente a la vez.
```

**Inglés:**

```text
Dosana is a medication reminder app. The user chooses the time of each dose, and the app uses exact alarms to notify them at that time, repeat the reminder every few minutes if the dose is not logged, and offer Snooze from the notification. A reminder that arrives minutes or hours late can cause the person to take their medication late or miss it. The user grants this permission; without it, the app falls back to approximate reminders. Only one pending alarm is scheduled at a time.
```

Otros permisos, sin formulario:

- `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `WAKE_LOCK`, `INTERNET`, `ACCESS_NETWORK_STATE`, `com.android.vending.BILLING`: permisos normales, no requieren declaración.
- **Servicio en primer plano** (*Foreground service*): la versión que publiques no debe incluirlo, así que no hay declaración. Si Play Console la pide al subir el AAB, avísale a quien programa la app: quedó un permiso que había que quitar.
- Fotos: se usa el selector de fotos del sistema; no hay permiso de fotos ni de almacenamiento que declarar.

## 11. Producto integrado «Dosana Pro» (`dosana_pro`)

### Antes de crearlo

1. Configura tu **perfil de pagos** (*Payments profile*): Play Console → Configuración → Perfil de pagos. Datos fiscales (RUT) y cuenta bancaria para recibir los pagos. Sin esto no puedes vender.
2. Sube al menos una versión de la app (por ejemplo, a **Prueba interna**). Play Console solo permite crear productos cuando ya hay un AAB con la biblioteca de facturación.

### Crearlo

Ruta: **Monetizar con Play → Productos → Productos únicos** (*Monetize with Play → Products → One-time products*) → **Crear producto único**.

| Campo | Valor |
|---|---|
| ID del producto (*Product ID*) | `dosana_pro` (exacto, en minúsculas; **no se puede cambiar ni reutilizar después**) |
| Nombre (ES) | `Dosana Pro` |
| Descripción (ES) | `Compra única: modo cuidador, gráficos y patrones, PDF con gráficos, respaldos cifrados y 7 paletas.` |
| Nombre (EN) | `Dosana Pro` |
| Descripción (EN) | `One-time purchase: caregiver mode, charts and patterns, PDF with charts, encrypted backups, 7 palettes.` |
| Nombre (PT) | `Dosana Pro` |
| Descripción (PT) | `Compra única: modo cuidador, gráficos e padrões, PDF com gráficos, backups criptografados e 7 paletas.` |
| Opción de compra (*Purchase option*) | **Comprar** (*Buy*), no alquiler. No es una suscripción y no se consume: se compra una sola vez. |
| Estado | **Activo** |

Las descripciones tienen menos de 200 caracteres; Play Console te avisa si alguna supera el límite.

### Precio sugerido

Propuesta: **USD 4,99** como precio base, con precios locales más bajos en Latinoamérica:

| País | Precio sugerido | Equivalente aproximado |
|---|---|---|
| Estados Unidos, Canadá | USD 4,99 / CAD 6,99 | USD 5 |
| España, Portugal y resto de la zona euro | EUR 4,99 | USD 5–6 |
| Chile | CLP 2.490 | USD 2,5–3 |
| México | MXN 49 | USD 2,5–3 |
| Brasil | BRL 14,90 | USD 2,5–3 |
| Colombia | COP 9.900 | USD 2,5 |
| Perú | PEN 9,90 | USD 2,5–3 |
| Argentina y otros | Deja la conversión automática de Play y revisa cada pocos meses | — |

Por qué:

- **Compra única, sin suscripción:** el precio debe sentirse justo para un pago que dura para siempre y cubre funciones extra, no las básicas (recordatorios, stock, salud y reporte siguen gratis).
- **Latinoamérica vs. Estados Unidos y Europa:** con la conversión automática, USD 4,99 en Chile quedarían entre CLP 4.500 y 5.000. En Latinoamérica el poder de compra es menor y mucha gente ya gasta cada mes en medicamentos, así que un precio de unos USD 2,5–3 hace más fácil decidirse por Pro. Donde el poder de compra es mayor, USD 4,99 sigue siendo un precio moderado para una compra única.
- **Terminaciones locales** (2.490, 49, 14,90): se ven como precios normales en cada país.
- Puedes subir o bajar el precio cuando quieras; quienes ya compraron no pagan de nuevo.

Cómo poner los precios locales: en la opción de compra, define el precio base en USD, deja que Play calcule el resto y luego edita a mano los países de la tabla. Ten en cuenta:

- En muchos países, incluido Chile, el precio que ve el comprador incluye impuestos que Google retiene. Tu ingreso es menor que el precio publicado.
- Google cobra una comisión por cada venta (15 % sobre el primer millón de dólares de ingresos al año). Revisa en Play Console que tu cuenta tenga ese nivel.
- Play Console aplica precios mínimos y máximos por país. Si rechaza un precio, usa el más cercano que acepte.

### Probar la compra sin pagar

Play Console → **Configuración → Prueba de licencias** (*License testing*): agrega los correos de Gmail de quienes van a probar. Esas cuentas ven una tarjeta de prueba al comprar Pro y no se les cobra. Agrégate tú y a algunas personas de la prueba cerrada.
