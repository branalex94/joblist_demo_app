# Desplegar BolsaTrabajo en Render

Esta guía usa dos servicios Docker para la aplicación y una base Render Postgres:

```text
Navegador -> frontend (Nginx) -> backend (Spring Boot) -> Render Postgres
```

El frontend reenvía `/api` al backend mediante Nginx. Configura los servicios en la misma región. Render asigna `PORT=10000` a los web services por defecto; los Dockerfile y Nginx de este repositorio ya aceptan ese puerto. Consulta [Docker en Render](https://render.com/docs/docker), [web services y puertos](https://render.com/docs/web-services) y [red privada](https://render.com/docs/private-network).

> **Estado actual:** el despliegue funcional para probar registro requiere temporalmente el perfil `local` (paso 3). El backend aún no incluye un proveedor SMS para `prod`; integra uno antes de activar el perfil de producción. La sección “Antes de producción” enumera este y otros pendientes.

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
4. Agrega estas variables en **Environment**. Para probar ahora, usa temporalmente `SPRING_PROFILES_ACTIVE=local` y añade `logging.level.co.brandon.bolsatrabajo.auth.application.LocalPhoneVerificationSender=DEBUG` para ver el código de registro en los logs. Para `prod`, configura las claves RSA externas listadas en la tabla e integra primero un proveedor SMS.

   | Variable | Valor |
   | --- | --- |
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `PORT` | `10000` (Render lo asigna como valor por defecto) |
   | `DB_URL` | `jdbc:postgresql://<HOST_INTERNO>:5432/<NOMBRE_DB>` |
   | `DB_USERNAME` | Usuario de Render Postgres |
   | `DB_PASSWORD` | Contraseña de Render Postgres |
   | `JPA_DDL_AUTO` | `validate` (valor por defecto; puede omitirse). No uses `update` ni `create` |
   | `CORS_ALLOWED_ORIGINS` | URL pública del frontend, por ejemplo `https://bolsatrabajo-ui.onrender.com` |
   | `JWT_PRIVATE_KEY_LOCATION` | `file:/etc/secrets/private_key.pem` |
   | `JWT_PUBLIC_KEY_LOCATION` | `file:/etc/secrets/public_key.pem` |

5. Solo para el perfil `prod`, genera una pareja RSA fuera del repositorio. Por ejemplo, con OpenSSL:

   ```bash
   openssl genpkey -algorithm RSA -out private_key.pem -pkeyopt rsa_keygen_bits:2048
   openssl pkey -in private_key.pem -pubout -out public_key.pem
   ```

6. Solo para el perfil `prod`, en **Environment → Secret Files**, crea `private_key.pem` y `public_key.pem` y pega el contenido correspondiente. Render expone esos archivos en `/etc/secrets/`; no subas las claves al repositorio ni las agregues a la imagen. Consulta [variables y archivos secretos](https://render.com/docs/configure-environment-variables).
7. Para la prueba temporal `local`, omite los pasos 5 y 6 y despliega. El endpoint `/api/public/health` debe responder correctamente. Para desplegar con `prod`, completa antes la integración del sender SMS descrita abajo.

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
2. Prueba el registro, verificación, login, búsqueda de ofertas y las pantallas que usan la API.
3. Si una petición falla, revisa los logs del frontend y backend; confirma la URL interna, `PORT`, CORS y los datos de conexión a Postgres.

## Verificación de registro antes de integrar SMS

El backend actual solo contiene `LocalPhoneVerificationSender`, activo con el perfil `local`. No hay todavía un proveedor de SMS para `prod`; con `SPRING_PROFILES_ACTIVE=prod` el contexto del backend no tiene un `PhoneVerificationSender` y el servicio no puede iniciar hasta integrar uno.

Para una prueba temporal aislada, cambia `SPRING_PROFILES_ACTIVE` a `local` y agrega la propiedad `logging.level.co.brandon.bolsatrabajo.auth.application.LocalPhoneVerificationSender=DEBUG` para obtener el código en los logs del backend. Esto **no es configuración de producción**: el sender escribe teléfono y código en logs, y las claves locales se generan en el filesystem del contenedor, por lo que pueden cambiar al reiniciar. Limita la prueba a datos ficticios, no la dejes expuesta y vuelve al perfil `prod` después de integrar un proveedor de SMS y configurar claves externas persistentes. No uses `local` para cuentas reales.

## Antes de producción

- Implementa y configura un proveedor real para `PhoneVerificationSender`.
- Despliega sobre una base **vacía** y **no** definas `SPRING_FLYWAY_BASELINE_ON_MIGRATE`: Flyway crea el esquema al arrancar. Verifica `flyway_schema_history` según [Primer despliegue en producción](database-migrations.md#primer-despliegue-en-producción).
- Mantén el perfil `prod`, las claves RSA como archivos secretos y los secretos de base de datos fuera del repositorio.
- Comprueba respaldos y retención de Render Postgres, y el comportamiento de los servicios según el plan de Render elegido.
- No despliegues el `docker-compose.yml` como sustituto de los servicios gestionados: está pensado para ejecución local.
