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
| PATCH | `/admin/accounts/{id}/suspension` | Moderador o administrador | Suspensión temporal (`suspendedUntil`) o permanente (`null`), con motivo |
| PATCH | `/admin/accounts/{id}/restore` | Moderador o administrador | Restaurar cuenta con motivo |
| GET, POST | `/admin/categories` | Administrador | Listar o crear categorías |
| PATCH | `/admin/categories/{id}` | Administrador | Renombrar categoría |
| PATCH | `/admin/categories/{id}/deactivate` | Administrador | Desactivar sin borrar referencias históricas |
| GET | `/admin/company-verifications/pending` | Moderador o administrador | Ver solicitudes pendientes |
| PATCH | `/admin/company-verifications/{id}` | Moderador o administrador | Revisar una solicitud |

Los endpoints `/admin/**` requieren un rol administrativo en el servidor. El guard del frontend mejora la navegación, pero no reemplaza esta autorización.

## Configuración y seguridad

El perfil local (`local`) tiene valores de desarrollo para PostgreSQL y crea claves RSA en `.local-keys/` (ignoradas por Git). El resto de perfiles requiere `DB_USERNAME`, `DB_PASSWORD`, `JWT_PRIVATE_KEY_LOCATION` y `JWT_PUBLIC_KEY_LOCATION`. `CORS_ALLOWED_ORIGINS` acepta orígenes explícitos, separados por comas; no acepta `*`.

La aplicación permite configurar `JPA_DDL_AUTO`; el valor inicial es `update` para facilitar el desarrollo. En despliegues controlados, usa migraciones de esquema y configura `JPA_DDL_AUTO=validate`. No reutilices las credenciales de ejemplo ni las claves locales en producción.

## Ejecución local

1. Instala Docker Desktop y confirma que Docker Engine está iniciado.
2. Opcionalmente copia `.env.example` a `.env` y configura credenciales locales.
3. En la raíz, ejecuta `docker compose up --build`.
4. Abre `http://localhost:4200`; la aplicación usa el proxy `/api` de Nginx. La API directa responde en `http://localhost:8080/api/public/health`.
5. `docker compose down` apaga los servicios y conserva los datos. `docker compose up -d` vuelve a iniciarlos con los volúmenes existentes.

Para ejecutar las aplicaciones con herramientas locales, consulta [backend/README.md](../backend/README.md) y [frontend/README.md](../frontend/README.md). Las pruebas se ejecutan con `backend/mvnw.cmd test` y `cd frontend; npm test -- --watch=false --browsers=ChromeHeadless`.
