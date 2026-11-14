# Referencia de API

La API usa el prefijo `/api`. En desarrollo local responde en `http://localhost:8080/api`; con Docker Compose se accede a través de `http://localhost:4200/api` mediante el proxy de Nginx.

Las rutas protegidas reciben `Authorization: Bearer <accessToken>`. El endpoint de login entrega un access token JWT de una hora y un refresh token opaco de siete días. El backend rota y revoca refresh tokens. Los errores usan JSON con `timestamp`, `status`, `error`, `message` y `path`.

## Cuentas y sesión

| Método | Ruta | Acceso | Uso |
|---|---|---|---|
| POST | `/auth/register` | Público | Registrar cuenta |
| POST | `/auth/verify-phone` | Público | Confirmar código telefónico |
| POST | `/auth/resend-verification` | Público | Reenviar código |
| POST | `/auth/login` | Público | Iniciar sesión |
| POST | `/auth/refresh` | Público con refresh token | Rotar sesión |
| POST | `/auth/logout` | Público con refresh token | Revocar sesión |
| POST | `/auth/recovery` | Público | Solicitar recuperación |
| POST | `/auth/recovery/confirm` | Público | Confirmar recuperación |
| GET, PATCH | `/me` | Cuenta activa | Consultar y actualizar su perfil |
| GET, POST | `/me/company-verification` | Cuenta activa | Consultar o solicitar verificación de empresa |

## Ofertas, categorías y perfiles laborales

| Método | Ruta | Acceso | Uso |
|---|---|---|---|
| GET | `/categories` | Público | Categorías activas |
| GET | `/offers?q=&categoryId=&type=&municipality=&page=&size=` | Público | Buscar ofertas activas, paginadas |
| GET | `/offers/{offerId}` | Público | Detalle de oferta activa |
| POST | `/offers` | Cuenta activa con teléfono verificado | Crear oferta pendiente de revisión |
| PATCH | `/offers/{offerId}` | Titular | Editar oferta propia |
| POST | `/offers/{offerId}/close` | Titular | Cerrar oferta propia |
| GET | `/offers/mine` | Cuenta activa | Consultar ofertas propias |
| GET | `/profiles?q=&page=&size=` | Cuenta autenticada | Buscar perfiles laborales públicos |
| GET, PUT | `/profiles/me` | Titular | Consultar y editar perfil laboral propio |

La búsqueda pública de ofertas devuelve DTOs sin teléfono ni dirección. Los perfiles públicos tampoco muestran teléfono, documento ni dirección exacta.

## Postulaciones y contacto

| Método | Ruta | Acceso | Uso |
|---|---|---|---|
| POST | `/applications` | Postulante activo con teléfono verificado | Postularse a una oferta disponible; cuerpo `{ "offerId": 123 }` |
| GET | `/applications/mine` | Titular | Historial de postulaciones |
| GET | `/offers/{offerId}/applications` | Empresa titular de la oferta | Ver postulantes, sin sus teléfonos |
| PATCH | `/applications/{applicationId}/status` | Empresa titular | Actualizar estado del proceso |
| GET | `/applications/{applicationId}/contact` | Empresa verificada titular | Revelar teléfono solo para esa postulación |

El servidor vuelve a comprobar la empresa verificada, titularidad y postulación al revelar el contacto. El cliente no puede otorgarse acceso usando el indicador `contactAvailable`.

## Reportes y moderación

| Método | Ruta | Acceso | Uso |
|---|---|---|---|
| POST | `/reports` | Cuenta activa verificada | Reportar objetivo `OFFER` o `USER` |
| GET | `/admin/reports/queue` | Moderador o administrador | Cola agrupada por objetivo |
| GET | `/admin/reports` | Moderador o administrador | Reportes abiertos individuales |
| PATCH | `/admin/reports/{id}/resolution` | Moderador o administrador | Cuerpo `{ "decision": "RESOLVE" o "DISMISS", "reason": "..." }` |
| GET | `/admin/offers/pending` | Moderador o administrador | Ofertas pendientes |
| PATCH | `/admin/offers/{id}/review` | Moderador o administrador | Aprobar o rechazar con motivo |
| PATCH | `/admin/offers/{id}/moderation?action=HIDE\|RESTORE\|CLOSE` | Moderador o administrador | Ocultar, restaurar o cerrar con motivo |
| POST | `/appeals` | Titular, incluso con cuenta suspendida | Apelar suspensión propia o decisión sobre oferta propia |
| GET | `/admin/appeals/queue` | Moderador o administrador | Apelaciones pendientes |
| PATCH | `/admin/appeals/{id}/resolution` | Moderador o administrador | Resolver apelación con decisión y motivo |
| GET | `/notifications/mine` | Titular | Avisos de moderación propios |
| GET | `/admin/actions` | Moderador o administrador | Historial auditable |

Los reportantes no se exponen a las personas reportadas. La decisión y el motivo se comunican al afectado mediante notificaciones.

## Administración

| Método | Ruta | Acceso | Uso |
|---|---|---|---|
| GET | `/admin/accounts` | Moderador o administrador | Listar cuentas y su estado |
| PATCH | `/admin/accounts/{id}/suspension` | Moderador o administrador | Suspensión temporal (`suspendedUntil`) o permanente (`null`), con motivo. Ver [protección de cuentas administradoras](#protección-de-cuentas-administradoras) |
| PATCH | `/admin/accounts/{id}/restore` | Moderador o administrador | Restaurar cuenta con motivo |
| GET | `/admin/company-verifications/pending` | Moderador o administrador | Solicitudes de verificación de empresa pendientes |
| PATCH | `/admin/company-verifications/{verificationId}` | Moderador o administrador | Cuerpo `{ "approved": true\|false, "reason": "..." }`; aprobar otorga el rol `EMPLOYER` |
| GET, POST | `/admin/categories` | Administrador | Listar o crear categorías |
| PATCH | `/admin/categories/{id}` | Administrador | Renombrar categoría |
| PATCH | `/admin/categories/{id}/deactivate` | Administrador | Desactivar sin borrar referencias históricas |
| GET | `/admin/company-verifications/pending` | Moderador o administrador | Ver solicitudes pendientes |
| PATCH | `/admin/company-verifications/{id}` | Moderador o administrador | Revisar una solicitud |

### Protección de cuentas administradoras

`PATCH /admin/accounts/{id}/suspension` aplica estas reglas cuando la cuenta destino tiene el rol `ADMIN`. El rol de quien actúa se lee de la base de datos, no del token:

| Situación | Respuesta |
|---|---|
| Quien actúa no es administrador (por ejemplo, un moderador) | `403` — la cuenta no cambia y sus sesiones no se revocan |
| El destino es la única cuenta administradora activa | `409` — la cuenta sigue activa |
| Un administrador suspende a otro y queda al menos un administrador activo | Se aplica como en cualquier otra cuenta |

Dos administradores que se suspendan a la vez siendo los únicos activos se serializan: como máximo una suspensión se aplica. La suspensión permanente automática por reincidencia (cinco reportes válidos tras una suspensión temporal) **no se aplica** a cuentas administradoras; sus reportes quedan abiertos para revisión manual.

Estas reglas no cubren el acceso del operador a la base de datos: el alta, la recuperación y el bloqueo de administradores se hacen con `ops/sql/bootstrap-admin.sql` (ver `docs/ops-admin-recovery.md`).

Los endpoints `/admin/**` requieren un rol administrativo en el servidor. El guard del frontend mejora la navegación, pero no reemplaza esta autorización.

## Configuración y seguridad

El perfil local (`local`) tiene valores de desarrollo para PostgreSQL y crea claves RSA en `.local-keys/` (ignoradas por Git). El resto de perfiles requiere `DB_USERNAME`, `DB_PASSWORD`, `JWT_PRIVATE_KEY_LOCATION` y `JWT_PUBLIC_KEY_LOCATION`. `CORS_ALLOWED_ORIGINS` acepta orígenes explícitos, separados por comas; no acepta `*`.

El esquema lo crean las migraciones de Flyway (`backend/src/main/resources/db/migration`) al arrancar; Hibernate solo lo valida (`JPA_DDL_AUTO=validate`, valor por defecto). No uses `update` ni `create`. Consulta [migraciones de base de datos](database-migrations.md) para agregar migraciones, desplegar sobre una base vacía o adoptar una existente. No reutilices las credenciales de ejemplo ni las claves locales en producción.

## Ejecución local

1. Instala Docker Desktop y confirma que Docker Engine está iniciado.
2. Opcionalmente copia `.env.example` a `.env` y configura credenciales locales.
3. En la raíz, ejecuta `docker compose up --build`.
4. Abre `http://localhost:4200`; la aplicación usa el proxy `/api` de Nginx. La API directa responde en `http://localhost:8080/api/public/health`.
5. `docker compose down` apaga los servicios y conserva los datos. `docker compose up -d` vuelve a iniciarlos con los volúmenes existentes.

### Códigos de verificación en local

El backend no envía SMS todavía. El canal de entrega se elige con `app.verification.sender` (variable `APP_VERIFICATION_SENDER`); el único valor disponible es `log`, que escribe en el log del backend, a nivel `INFO`, una línea `VERIFICATION_CODE phone=<teléfono> code=<código>`. El perfil `local` lo selecciona en `application-local.properties`, así que en desarrollo no hace falta configurar nada. Con Docker Compose:

```powershell
docker compose logs backend | Select-String "VERIFICATION_CODE"
```

Fuera del perfil `local` la variable es obligatoria; sin ella el backend no inicia. El procedimiento para entregar los códigos a mano en un despliegue está en [deploy-render.md](deploy-render.md).

### Cuenta administradora local

**Solo para el perfil `local`.** No existe aún un mecanismo de alta del primer administrador en producción; se define en el change `bootstrap-platform-admin`.

1. Registra una cuenta y verifica su teléfono (desde `http://localhost:4200/register` o con `POST /auth/register` y `POST /auth/verify-phone`).
2. Promuévela a `ADMIN` con el teléfono exactamente como se registró:

   ```powershell
   docker compose exec db psql -U postgres -d bolsa_trabajo -c "INSERT INTO account_roles (account_id, role) SELECT id, 'ADMIN' FROM user_accounts u WHERE u.phone = '+573001234567' AND u.phone_verified AND u.status = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM account_roles r WHERE r.account_id = u.id AND r.role = 'ADMIN');"
   ```

   Usa `'MODERATOR'` en lugar de `'ADMIN'` para crear un moderador. Si cambiaste `DB_USERNAME` o `DB_NAME` en `.env`, ajusta `-U` y `-d`. La salida `INSERT 0 1` confirma el cambio; `INSERT 0 0` indica que el teléfono no existe, no está verificado o ya era administrador.
3. Inicia sesión de nuevo o renueva la sesión con `POST /auth/refresh`: los roles viajan en el access token y solo se actualizan al emitir uno nuevo.

### Prueba de extremo a extremo de la API

`scripts/e2e-api.ps1` recorre contra el stack local los flujos de registro, verificación, publicación, moderación, verificación de empresa, postulación, revelación de contacto, reportes, suspensión, apelación y cierre de sesión, con casos permitidos y denegados. Crea cuentas nuevas en cada ejecución (no modifica datos existentes) y aplica el procedimiento de cuenta administradora local descrito arriba.

```powershell
docker compose up -d --build
.\scripts\e2e-api.ps1                     # flujos de la API
.\scripts\e2e-api.ps1 -VerifyPersistence  # además reinicia el stack y comprueba que los datos se conservan
```

Termina con código `0` si todas las comprobaciones pasan. Si cambiaste `DB_USERNAME` o `DB_NAME`, usa `-DbUser` y `-DbName`.

Para ejecutar las aplicaciones con herramientas locales, consulta [backend/README.md](../backend/README.md) y [frontend/README.md](../frontend/README.md). Las pruebas se ejecutan con `backend/mvnw.cmd test` y `cd frontend; npm test -- --watch=false --browsers=ChromeHeadless`.
