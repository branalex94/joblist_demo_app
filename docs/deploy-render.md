# Desplegar BolsaTrabajo en Render

Esta guía usa dos servicios Docker para la aplicación y una base Render Postgres:

```text
Navegador -> frontend (Nginx) -> backend (Spring Boot) -> Render Postgres
```

El frontend reenvía `/api` al backend mediante Nginx. Configura los servicios en la misma región. Render asigna `PORT=10000` a los web services por defecto; los Dockerfile y Nginx de este repositorio ya aceptan ese puerto. Consulta [Docker en Render](https://render.com/docs/docker), [web services y puertos](https://render.com/docs/web-services) y [red privada](https://render.com/docs/private-network).

> **Estado actual:** el despliegue usa el perfil `prod`. El backend todavía no envía SMS: los códigos de verificación se escriben en el log y un operador los entrega a mano (ver [Entrega manual de códigos de verificación](#entrega-manual-de-códigos-de-verificación-piloto-cerrado)). Esto es válido solo para un piloto cerrado; la sección “Antes de abrir al público” enumera lo que falta.

## 1. Publicar el repositorio

1. Sube este repositorio a GitHub o a otro proveedor compatible con Render.
2. En Render, crea un proyecto para BolsaTrabajo y conecta el repositorio.
3. Despliega los servicios descritos abajo desde la rama que usarás para la prueba.

## 2. Crear la base de datos

1. En Render crea una instancia **Postgres** en la misma región de los servicios.
2. Guarda el nombre de la base, usuario, contraseña y hostname interno desde **Connect**. Usa la conexión interna para que el tráfico permanezca en la red privada de Render. La conexión interna funciona cuando los recursos están en la misma región; ver [conectar Render Postgres](https://render.com/docs/postgresql-creating-connecting).
3. No uses la base de datos del `docker-compose.yml` en Render: Compose es solo para desarrollo local.
4. Deja la base vacía: el backend crea el esquema con Flyway en el primer arranque (ver [migraciones de base de datos](database-migrations.md)).

## 3. Desplegar el backend

1. Crea un **Web Service** desde el mismo repositorio y selecciona **Docker**.
2. En **Root Directory**, indica `backend`. Usa `Dockerfile` como ruta del Dockerfile. Así el contexto de compilación coincide con el `pom.xml` y `src` que usa el Dockerfile.
3. Selecciona la misma región de Postgres y configura el health check como `/api/public/health`. Mantén el backend como un **Web Service** con URL pública para que funcione también si Render limita el ingreso por red privada en el plan elegido.
4. Agrega estas variables en **Environment**. `SPRING_PROFILES_ACTIVE=prod` es obligatorio: si se omite, el backend arranca con el perfil `local` por defecto. `APP_VERIFICATION_SENDER` también es obligatorio fuera de `local`; sin ella el backend no inicia.

   | Variable | Valor |
   | --- | --- |
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `APP_VERIFICATION_SENDER` | `log` (canal provisional: escribe los códigos en el log para entrega manual; ver la sección de entrega manual) |
   | `PORT` | `10000` (Render lo asigna como valor por defecto) |
   | `DB_URL` | `jdbc:postgresql://<HOST_INTERNO>:5432/<NOMBRE_DB>` |
   | `DB_USERNAME` | Usuario de Render Postgres |
   | `DB_PASSWORD` | Contraseña de Render Postgres |
   | `JPA_DDL_AUTO` | `validate` (valor por defecto; puede omitirse). No uses `update` ni `create` |
   | `CORS_ALLOWED_ORIGINS` | URL pública del frontend, por ejemplo `https://bolsatrabajo-ui.onrender.com` |
   | `JWT_PRIVATE_KEY_LOCATION` | `file:/etc/secrets/private_key.pem` |
   | `JWT_PUBLIC_KEY_LOCATION` | `file:/etc/secrets/public_key.pem` |
   | `SECURITY_SESSION_PRIVILEGED_IDLE_TIMEOUT` | Opcional. Inactividad máxima de `ADMIN` y `MODERATOR`; por defecto `PT15M` |
   | `SECURITY_SESSION_PRIVILEGED_ABSOLUTE_LIFETIME` | Opcional. Duración máxima de su sesión desde el inicio de sesión; por defecto `PT8H` |
   | `SECURITY_SESSION_PRIVILEGED_ACCESS_TOKEN_TTL` | Opcional. Vigencia de su token de acceso; por defecto `PT5M` |
   | `APP_CONTACT_DEFAULT_COUNTRY_CODE` | Opcional. Indicativo que se antepone a los teléfonos nacionales de 10 dígitos sin `+` al armar el enlace de WhatsApp; por defecto `57` |
   | `APP_CONTACT_WHATSAPP_MESSAGE` | Opcional. Mensaje prellenado del enlace de WhatsApp; `{title}` se reemplaza por el título de la oferta. Por defecto: `Hola, te contacto por la oferta "{title}" de Bolsa de trabajo Pto Asís` |
   | `APP_CONTACT_REVEAL_DAILY_LIMIT` | Opcional. Máximo de ofertas de servicio distintas cuyo contacto puede obtener una misma cuenta en una ventana móvil de 24 horas (anti-raspado); superado, responde `429` `CONTACT_REVEAL_LIMIT`. Por defecto `30` |
   | `APP_MODERATION_OFFER_REPORT_THRESHOLD` | Opcional. Personas distintas con un reporte abierto que envían una oferta activa a revisión (deja de ser pública hasta que un moderador la decide). Debe ser al menos `1`; con un valor menor el backend no arranca. Por defecto `3` |

   Los tres valores de sesión privilegiada usan formato ISO-8601 y se validan al iniciar: deben ser positivos, la inactividad mayor que la vigencia del token de acceso, y la duración absoluta no menor que la inactividad. Si no lo son, el backend no arranca y el mensaje nombra la propiedad. Pasada la inactividad máxima o la duración absoluta, la persona vuelve a iniciar sesión; los usuarios sin rol administrativo no se ven afectados.

5. Genera una pareja RSA fuera del repositorio. Por ejemplo, con OpenSSL:

   ```bash
   openssl genpkey -algorithm RSA -out private_key.pem -pkeyopt rsa_keygen_bits:2048
   openssl pkey -in private_key.pem -pubout -out public_key.pem
   ```

6. En **Environment → Secret Files**, crea `private_key.pem` y `public_key.pem` y pega el contenido correspondiente. Render expone esos archivos en `/etc/secrets/`; no subas las claves al repositorio ni las agregues a la imagen. Consulta [variables y archivos secretos](https://render.com/docs/configure-environment-variables).
7. Despliega. El endpoint `/api/public/health` debe responder correctamente y los logs del arranque deben incluir la advertencia `Canal de verificación provisional 'log' activo`. Si el servicio no inicia con el mensaje `No hay canal de entrega de códigos de verificación`, falta definir `APP_VERIFICATION_SENDER`.

## 4. Desplegar el frontend

1. Crea otro **Web Service** desde el repositorio y selecciona **Docker**.
2. Configura **Root Directory** como `frontend` y la ruta Dockerfile como `Dockerfile`.
3. Usa la misma región del backend y agrega estas variables:

   | Variable | Valor |
   | --- | --- |
   | `PORT` | `10000` (Render lo asigna como valor por defecto) |
   | `BACKEND_URL` | `https://<BACKEND>.onrender.com` |

   Usa la URL pública del backend para que esta ruta funcione con los planes que no reciben tráfico por red privada. Si el plan del backend permite conexiones entrantes privadas, puedes usar `http://<HOST_INTERNO_BACKEND>:10000` desde **Connect → Internal**; el puerto `10000` enruta al servidor HTTP principal de un web service.
4. Despliega. Abre la URL pública del frontend y comprueba que carga la aplicación.
5. Cuando conozcas la URL definitiva del frontend, actualiza `CORS_ALLOWED_ORIGINS` en el backend con esa URL exacta y vuelve a desplegarlo.

## 5. Verificar la aplicación

1. Abre `https://<FRONTEND>.onrender.com/api/public/health`; debe devolver la respuesta de salud del backend a través del proxy del frontend.
2. Prueba el registro, verificación (los códigos se obtienen de los logs; ver la sección siguiente), login, búsqueda de ofertas y las pantallas que usan la API.
3. Si una petición falla, revisa los logs del frontend y backend; confirma la URL interna, `PORT`, CORS y los datos de conexión a Postgres.

## 6. Crear el primer administrador

Con el backend desplegado y la base migrada, crea al primer administrador **antes de abrir el piloto**: sin él ninguna pantalla administrativa (moderación, verificación de empresas, categorías) es utilizable. Es un procedimiento del operador con un script SQL, sin contraseñas: sigue [Acceso administrativo: alta, recuperación y bloqueo](ops-admin-recovery.md#primer-administrador-paso-a-paso). El mismo documento cubre la recuperación de emergencia y el bloqueo de una cuenta comprometida.

## Entrega manual de códigos de verificación (piloto cerrado)

Con `APP_VERIFICATION_SENDER=log` el backend no envía mensajes: cada vez que se emite un código escribe en los logs una línea como

```text
VERIFICATION_CODE phone=+573001234567 code=042917
```

Un **operador** con acceso a los logs de Render se lo entrega a la persona. Este canal no prueba que la persona posea el teléfono: lo atesta el operador, por eso solo es aceptable para un piloto cerrado con usuarios conocidos.

**Cuándo se necesita un código:** al registrar una cuenta y al pedir un reenvío de la verificación.

**Procedimiento**

1. La persona registra su cuenta (o pide reenviar el código) y avisa al operador por un canal acordado, indicando su número.
2. El operador abre el servicio del backend en Render, pestaña **Logs**, y busca `VERIFICATION_CODE` (puede añadir el número de teléfono a la búsqueda).
3. Toma el código de la línea más reciente que coincida con ese teléfono y se lo entrega a la persona por un medio directo (por ejemplo, un mensaje de WhatsApp a ese mismo número).
4. La persona escribe el código en la pantalla de verificación.

**Plazos y límites**

- El código vence a los **10 minutos**. Se puede cambiar con la variable `SECURITY_VERIFICATION_CODE_TTL` (formato ISO-8601, por ejemplo `PT30M`) si la entrega manual tarda más.
- Hay **60 segundos** de espera entre reenvíos y un máximo de **3 envíos por ventana de 15 minutos** por teléfono; después de 5 intentos fallidos el código deja de ser válido y hay que pedir uno nuevo.
- Un reenvío invalida el código anterior: entrega siempre el de la línea más reciente.

**Condiciones del piloto**

- Restringe a los logs del backend a las personas que operan la plataforma: quien los lee puede verificar cualquier teléfono.
- No reenvíes los logs a servicios externos de agregación mientras use este canal; los códigos y teléfonos aparecen en claro.
- No lo uses para abrir la plataforma al público general. La recuperación de contraseña por código funciona con este mismo procedimiento (el operador entrega el código), pero no escala más allá del piloto; la apelación de suspensiones sin sesión queda fuera hasta tener un proveedor real de SMS.

## Antes de abrir al público

- Opera con al menos dos administradores (ver [ops-admin-recovery.md](ops-admin-recovery.md)).
- Implementa y configura un proveedor real de SMS (change `add-sms-verification-provider`), cambia `APP_VERIFICATION_SENDER` y retira el procedimiento manual anterior.
- Despliega sobre una base **vacía** y **no** definas `SPRING_FLYWAY_BASELINE_ON_MIGRATE`: Flyway crea el esquema al arrancar. Verifica `flyway_schema_history` según [Primer despliegue en producción](database-migrations.md#primer-despliegue-en-producción).
- Mantén el perfil `prod`, las claves RSA como archivos secretos y los secretos de base de datos fuera del repositorio.
- Comprueba respaldos y retención de Render Postgres, y el comportamiento de los servicios según el plan de Render elegido.
- No despliegues el `docker-compose.yml` como sustituto de los servicios gestionados: está pensado para ejecución local.
