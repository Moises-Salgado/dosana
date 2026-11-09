# Lista de pasos para publicar Dosana en Google Play

Guía paso a paso, sin conocimientos de programación. Marca cada casilla al terminar.
Archivos de apoyo en esta carpeta:

- [listing.md](listing.md): textos de la ficha, capturas y gráfico.
- [privacy-policy.md](privacy-policy.md): política de privacidad.
- [play-console-answers.md](play-console-answers.md): respuestas de los formularios y el producto Dosana Pro.

**Tiempo total estimado:** de 3 a 5 semanas. La prueba cerrada dura al menos 14 días y las revisiones de Google pueden tardar varios días cada una.

---

## Estado de la app antes de publicar

- [x] Resumen de privacidad dentro de la app (Ajustes → Privacidad), en los tres idiomas.
- [ ] Cuando la política esté publicada en una URL (paso 9), pedir que se agregue ese enlace en Ajustes → Privacidad.
- [x] Los textos ya no dicen que la app no usa internet (el permiso lo agrega la biblioteca de compras de Google Play).
- [x] La versión final ya no incluye el permiso de servicio en primer plano.
- [x] Firma configurada: la llave de carga ya existe (paso 5) y `./gradlew bundleRelease` genera el AAB firmado.

---

## 1. Lo que necesitas tener a mano

- [ ] Una cuenta de Google que vayas a usar solo para publicar (recomendado), con verificación en dos pasos activada.
- [ ] Tu cédula de identidad o pasaporte vigente (Google verifica tu identidad).
- [ ] Una tarjeta de crédito o débito para pagar **USD 25, una sola vez**.
- [ ] Un correo de contacto público para la ficha (Google lo muestra a los usuarios).
- [ ] Un teléfono Android (Google puede pedirte que verifiques que tienes uno, con la app Google Play Console).
- [ ] Tu RUT y una cuenta bancaria, para cobrar las ventas de Dosana Pro.

## 2. Crear la cuenta de desarrollador

- [ ] Entra a https://play.google.com/console/signup con la cuenta de Google elegida.
- [ ] Tipo de cuenta: **Personal** («para mí»). La cuenta de organización requiere una empresa con número D-U-N-S; tiene la ventaja de no exigir la prueba cerrada de 14 días, pero si no tienes empresa, elige Personal.
- [ ] Nombre de desarrollador: es el nombre público que verán los usuarios en Play (puede ser tu nombre o un nombre de marca). Debe coincidir con el `<NOMBRE_DEL_DESARROLLADOR>` de la política de privacidad.
- [ ] Completa tus datos de contacto y paga los USD 25.

## 3. Verificar tu identidad

- [ ] Sube tu documento de identidad cuando Play Console lo pida. El nombre debe coincidir con el del perfil de pagos.
- [ ] Verifica tu correo y tu teléfono de contacto.
- [ ] Si te lo pide, instala la app **Google Play Console** en tu teléfono Android e inicia sesión para verificar el dispositivo.
- [ ] Espera la aprobación (suele tardar de unas horas a algunos días). Revisa tu correo.

## 4. Crear la app y el perfil de pagos

- [ ] Play Console → **Crear app**.
  - Nombre: `Dosana`
  - Idioma predeterminado: **Español (Latinoamérica) – es-419**
  - App o juego: **App**
  - Gratis o de pago: **Gratis** (Dosana Pro se vende dentro de la app; esto no se puede cambiar después a «de pago», y no hace falta).
  - Acepta las declaraciones (políticas del programa y leyes de exportación de EE. UU.).
- [ ] Play Console → **Configuración → Perfil de pagos**: crea el perfil de comerciante con tu RUT, dirección y cuenta bancaria. Sin esto no podrás vender Dosana Pro.

## 5. La llave de firma (muy importante)

Google solo acepta versiones firmadas con tu **llave de carga** (*upload key*), un archivo `.jks` con dos contraseñas. Si la pierdes, puedes pedirle a Google que la cambie, pero mientras tanto no podrás publicar actualizaciones.

- [x] La llave ya fue creada el 2026-11-09 y está en `C:\Users\misb_\.dosana\`:
  - `dosana-upload.jks`: la llave (alias `dosana-upload`, RSA 4096, válida por 27 años).
  - `keystore.properties`: dónde está la llave y su contraseña (la misma para el almacén y la llave). El proyecto lo lee automáticamente; está fuera del repositorio y fuera de OneDrive.
- [ ] **Haz dos copias de seguridad** de esos dos archivos (el `.jks` y `keystore.properties`, que contiene la contraseña), en dos lugares distintos y seguros. Por ejemplo:
  1. Un gestor de contraseñas (Bitwarden, 1Password o KeePass): guarda las contraseñas y adjunta el `.jks`.
  2. Un pendrive guardado en casa con tus documentos importantes, o una carpeta en la nube de otra cuenta con verificación en dos pasos.
- [ ] Nunca envíes el `.jks` ni las contraseñas por correo, WhatsApp o chat, ni los subas a GitHub.
- [ ] Al crear la primera versión (paso 7), acepta **Firma de apps de Play** (*Play App Signing*): Google guarda la llave definitiva de la app y tú solo usas la llave de carga. Es lo que permite recuperar el acceso si pierdes la llave de carga (Play Console → Prueba y lanzamiento → Configuración → Integridad de la app → Firma de apps → solicitar restablecimiento de la llave de carga).

## 6. Generar el archivo para Google Play (AAB)

- [ ] Abre la terminal de Android Studio (**View → Tool Windows → Terminal**) en la carpeta del proyecto.
- [ ] Si la terminal es Git Bash:

  ```bash
  export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
  ./gradlew bundleRelease
  ```

  Si es PowerShell:

  ```powershell
  $env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
  .\gradlew bundleRelease
  ```

- [ ] Espera el mensaje `BUILD SUCCESSFUL`. El archivo queda en:
  `C:\Users\misb_\AppData\Local\dosana-build\app\outputs\bundle\release\app-release.aab`
- [ ] Cada vez que subas una versión nueva, el **versionCode** debe ser mayor que el anterior (hoy es 3, versión 2.1.0). Si Play Console dice «ya se usó este código de versión», pide que lo suban en el proyecto y vuelve a generar el AAB.

## 7. Prueba interna (para ti y unas pocas personas)

La prueba interna no pasa por revisión larga y sirve para comprobar que todo funciona instalado desde Play.

- [ ] Play Console → **Prueba y lanzamiento → Pruebas → Prueba interna → Crear versión**.
- [ ] Acepta Firma de apps de Play si lo pregunta (paso 5).
- [ ] Sube `app-release.aab`.
- [ ] Notas de la versión en los tres idiomas, por ejemplo: «Primera versión de prueba» / «First test version» / «Primeira versão de teste».
- [ ] Guarda → Revisar versión → **Lanzar**.
- [ ] Pestaña **Testers**: crea una lista de correos (tú y 2 o 3 personas), guarda y copia el **enlace para unirse**. Ábrelo en tu teléfono, acepta y descarga Dosana desde Play.
- [ ] Comprueba en el teléfono: crear un medicamento, recibir un recordatorio (usa la alarma de prueba de 1 minuto), marcar la toma desde la notificación, exportar e importar un respaldo, y compartir el reporte.
- [ ] Revisa el **Informe previo al lanzamiento** (*Pre-launch report*) que Google genera al probar la app en varios teléfonos. Si muestra fallas, pásaselas a quien programa la app.

## 8. Crear Dosana Pro y probar la compra

- [ ] Sigue la sección 11 de [play-console-answers.md](play-console-answers.md): crear el producto `dosana_pro`, ponerle precio y activarlo.
- [ ] Play Console → **Configuración → Prueba de licencias**: agrega tu correo y los de las personas de prueba.
- [ ] En el teléfono, compra Pro con la tarjeta de prueba y confirma que se desbloquean el modo cuidador, los gráficos, el PDF con gráficos, los respaldos cifrados y las paletas.

## 9. Publicar la política de privacidad

- [ ] En [privacy-policy.md](privacy-policy.md), reemplaza `<NOMBRE_DEL_DESARROLLADOR>`, `<CORREO_DE_CONTACTO>` y `<FECHA_DE_VIGENCIA>`.
- [ ] Publícala en una página pública. La opción más simple es **Google Sites**:
  1. Entra a https://sites.google.com con tu cuenta y crea un sitio en blanco.
  2. Título: «Dosana – Política de privacidad».
  3. Pega el texto en español y, debajo, el texto en inglés (sin el comentario de instrucciones del inicio del archivo).
  4. **Publicar** → elige una dirección (por ejemplo `dosana-privacidad`) → en «Quién puede ver», que sea **pública**.
  5. Abre la dirección en una ventana de incógnito para confirmar que se ve sin iniciar sesión.

  Alternativa: GitHub Pages, si ya tienes cuenta en GitHub.
- [ ] Guarda la URL: va en Play Console (sección 1 de las respuestas) y en el enlace dentro de la app.

## 10. Completar «Contenido de la app»

Con [play-console-answers.md](play-console-answers.md) a mano, completa en **Política → Contenido de la app**:

- [ ] Política de privacidad
- [ ] Acceso a la app
- [ ] Anuncios
- [ ] ID de publicidad
- [ ] Clasificación del contenido
- [ ] Público objetivo y contenido
- [ ] Seguridad de los datos (primero revisa la biblioteca de Google Play Billing en el Índice de SDK, como se explica ahí)
- [ ] Apps de salud
- [ ] Funciones financieras, apps gubernamentales y apps de noticias

## 11. Ficha de Play Store

- [ ] **Presencia en Play Store → Ficha principal de la tienda**: pega título, descripción breve y descripción completa en español desde [listing.md](listing.md).
- [ ] Agrega las traducciones: **Inglés (en-US)** y **Portugués (pt-BR)**, con sus textos.
- [ ] Sube el ícono (512 × 512), el gráfico de funciones (1024 × 500) y las capturas de cada idioma (ver [listing.md](listing.md)).
- [ ] **Configuración de la tienda**: categoría **Medicina**, correo de contacto, sitio web (opcional; puede ser el de Google Sites).

## 12. Prueba cerrada: 12 personas durante 14 días

Es obligatoria para cuentas personales creadas después del 13 de noviembre de 2023: necesitas **al menos 12 testers inscritos durante 14 días seguidos** antes de pedir acceso a producción.

### Conseguir testers

- [ ] Invita a **15 o 20 personas**, no solo 12: si alguien se sale, el conteo baja y no llegas al mínimo.
- [ ] Familia, amigos, compañeros de trabajo, personas que toman medicamentos a diario o cuidan a alguien.
- [ ] Cada tester necesita una cuenta de Google (Gmail) y un teléfono Android 8.0 o superior.
- [ ] Elige cómo agruparlos:
  - **Grupo de Google** (recomendado): en https://groups.google.com → **Crear grupo** → nombre «Testers Dosana» → dirección, por ejemplo `testers-dosana@googlegroups.com`. Agrega a las personas como miembros. En Play Console pegas solo la dirección del grupo, y después agregas o quitas personas sin tocar Play Console.
  - **Lista de correos**: en Play Console, pega los Gmail separados por comas.

Mensaje sugerido para invitar:

```text
¡Hola! Estoy por publicar Dosana, una app para recordar y registrar medicamentos. Google me pide que 12 personas la prueben durante 14 días antes de lanzarla. ¿Me ayudas?
1. Abre este enlace con tu cuenta de Gmail en tu teléfono Android: <ENLACE_DE_LA_PRUEBA>
2. Toca «Convertirte en tester» y descarga Dosana desde Google Play.
3. Úsala unos minutos algunos días (puedes inventar un medicamento) y no salgas del programa de prueba durante 14 días.
Si algo falla o no se entiende, cuéntamelo. ¡Gracias!
```

### Crear la prueba

- [ ] Play Console → **Prueba y lanzamiento → Pruebas → Prueba cerrada** → usa el track que trae (Alpha) → **Administrar track**.
- [ ] **Países y regiones**: Chile y los países donde vivan tus testers.
- [ ] **Testers**: elige el Grupo de Google o la lista de correos. Agrega un correo o URL para comentarios.
- [ ] **Crear versión**: usa el mismo AAB de la prueba interna (botón **Promover versión → Prueba cerrada**) → Revisar → **Enviar a revisión**. Esta prueba sí la revisa Google (de horas a algunos días).
- [ ] Cuando esté aprobada, copia el **enlace para unirse** y envíalo con el mensaje de arriba.

### Durante los 14 días

- [ ] Revisa en el **Panel** de Play Console cuántos testers están inscritos y cuántos días llevas.
- [ ] Recuérdales a mitad de camino que sigan inscritos y que usen la app.
- [ ] Puedes publicar actualizaciones con correcciones durante la prueba; los testers las reciben desde Play.
- [ ] Lleva un registro simple: cuántas personas probaron, qué comentarios dieron y qué cambiaste. Google lo pregunta en el paso siguiente.

## 13. Solicitar acceso a producción

- [ ] Cuando se cumplan los 14 días con 12 o más testers, en el **Panel** aparece **Solicitar acceso a producción**.
- [ ] Responde con tu registro: cómo reclutaste a los testers, cuánto usaron la app, qué comentarios recibiste, qué mejoraste y por qué la app está lista.
- [ ] Google suele responder en unos 7 días. Si te lo niegan, explica qué falta; normalmente piden más tiempo de prueba o más participación.

## 14. Publicar en producción

- [ ] Revisa que todo en **Contenido de la app** esté en verde y que la ficha esté completa en los tres idiomas.
- [ ] **Prueba y lanzamiento → Producción → Países y regiones**: elige dónde publicar.
- [ ] **Crear versión**: promueve la última versión de la prueba cerrada. Notas de la versión en los tres idiomas.
- [ ] Usa **lanzamiento progresivo** (*staged rollout*): empieza con 20 % de los usuarios y, si no aparecen fallas en unos días, sube a 50 % y luego a 100 %.
- [ ] **Enviar a revisión**. Las apps de salud pueden tardar más en revisarse; espera unos días.
- [ ] Opcional: **Publicación administrada** (*Managed publishing*) te deja elegir el momento exacto en que la app aparece, después de aprobada.

---

## Después del lanzamiento

### Fallas y bloqueos (Android vitals)

Dosana no tiene ninguna herramienta propia de reporte de errores, así que **Android vitals es la única forma de saber si la app falla** en los teléfonos de los usuarios (solo incluye a quienes comparten diagnósticos con Google).

- [ ] Play Console → **Calidad → Android vitals**. Revísalo cada semana el primer mes y luego cada mes.
- [ ] Mira dos números: **tasa de fallas** (*crash rate*) y **tasa de ANR** (la app se congela). Google baja la visibilidad de las apps que superan cerca de 1,09 % de fallas o 0,47 % de ANR percibidos por los usuarios (y 8 % en un modelo de teléfono en particular).
- [ ] En **Fallas y ANR**, abre cada grupo, copia el detalle técnico (*stack trace*), el modelo del teléfono y la versión de Android, y pásaselo a quien programa la app.
- [ ] Si Play Console avisa que falta el archivo de desofuscación, pide que lo suban junto con la versión.

### Opiniones

- [ ] Play Console → **Calidad → Calificaciones y opiniones**. Responde en pocos días, con amabilidad y en el idioma de la persona.
- [ ] No des consejos médicos ni pidas datos de salud en una respuesta pública. Si hace falta, invita a escribir al correo de contacto.
- [ ] Si alguien dice que la alarma no sonó: casi siempre es el ahorro de batería del teléfono. Indícale la guía de batería y la alarma de prueba dentro de la app.

Respuesta sugerida para «la alarma no suena»:

```text
Gracias por avisar. En algunos teléfonos el ahorro de batería cierra las apps y el aviso no llega. En Dosana abre la guía de batería, sigue los pasos para la marca de tu teléfono y usa la alarma de prueba de 1 minuto. Si aun así no funciona, escríbenos a <CORREO_DE_CONTACTO> con la marca y el modelo del teléfono.
```

### Actualizaciones y obligaciones

- [ ] En cada versión nueva: versionCode mayor, notas en los tres idiomas y lanzamiento progresivo.
- [ ] Si la app cambia lo que hace con los datos (por ejemplo, una nueva biblioteca con conexión a internet), actualiza **a la vez** la política de privacidad y el formulario de Seguridad de los datos.
- [ ] Google exige cada año apuntar a una versión reciente de Android (*target API*) y usar versiones recientes de la biblioteca de compras. Revisa los correos y la **Bandeja de entrada** de Play Console y responde antes de las fechas límite.
- [ ] Nunca pierdas la llave de carga: revisa una vez al año que las dos copias del paso 5 sigan ahí.

### Ley chilena de datos personales (21.719)

- La Ley 21.719 tiene prevista su entrada en vigencia el **1 de diciembre de 2026**. El 28 de octubre de 2026 el Senado aprobó un proyecto para postergarla a 2027; revisa en qué quedó.
- Los datos de salud son **datos sensibles** según esa ley. Hoy Dosana no los recopila (quedan en el teléfono del usuario), por lo que el impacto es bajo, pero la política de privacidad debe seguir siendo exacta.
- Si algún día la app agrega servidores, cuentas o analítica, revisa las obligaciones de la ley (por ejemplo, el consentimiento para datos sensibles) antes de lanzarlo.
