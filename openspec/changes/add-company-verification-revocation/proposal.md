# Proposal

## Why

Una empresa verificada no puede dejar de serlo. `CompanyVerificationService.review` solo actúa sobre solicitudes `PENDING`, así que `VERIFIED` es un estado sin salida: si el NIT resulta falso o la empresa abusa de la plataforma, moderación no tiene cómo retirarle el rol `EMPLOYER`. Con `clarify-publisher-eligibility` ya archivado, publicar ofertas `JOB` exige ese rol (`requireEmployerForJob`), de modo que la revocación es lo que le da consecuencias reales a la verificación.

Otros changes ya dan por hecho que se puede revocar (los escenarios «La empresa pierde el rol» de `fix-offer-apply-eligibility` y `add-role-based-navigation`): este change es lo que los vuelve ciertos.

## What Changes

- **Nuevo estado `REVOKED` de la verificación y una acción de moderación para revocarla:** `PATCH /admin/company-verifications/{id}/revocation` con motivo obligatorio, sobre una verificación `VERIFIED`. Responde con la misma solicitud, ahora `REVOKED`, con el motivo, quién la revocó y cuándo.
- **Al revocar, en una sola transacción:**
  - la cuenta pierde el rol `EMPLOYER` (y con él, `contactAvailable` y las demás capacidades de empresa);
  - sus ofertas `JOB` en `ACTIVE` pasan a `INACTIVE`, con el motivo visible para su autora y sin ser públicas ni recibir postulaciones;
  - la autora recibe un aviso de moderación;
  - el historial de moderación registra la revocación y la inactivación de cada oferta.
- **Recuperación:** la empresa puede volver a solicitar la verificación (reutiliza la misma fila, como tras un rechazo). Cuando se le aprueba de nuevo, **guarda cada oferta `INACTIVE`**: una oferta `INACTIVE` ya es editable y, al guardarla, vuelve a `PENDING_REVIEW` para que moderación la apruebe. Mientras no esté verificada no puede editarla (`VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`).
- **Listado de verificaciones por estado:** `GET /admin/company-verifications?status=` (por defecto `PENDING`) para que moderación encuentre las `VERIFIED` que quiere revocar.
- **Pantalla de moderación:** la página de verificación de empresas gana el filtro «Pendientes» / «Verificadas» y la acción «Revocar verificación», con motivo obligatorio y confirmación. La pantalla de la empresa (`/company-verification`) muestra «Verificación revocada» con el motivo y ofrece volver a solicitarla. «Mis ofertas» rotula las ofertas inactivadas por esta causa con el motivo que ya muestra.
- **Quién puede revocar:** `ADMIN` y `MODERATOR`, igual que aprobar y rechazar.

### Endpoints (cumplen el contrato de la API: sobre `ApiResponse<T>`, errores con `code` estable)

| Método y ruta | Cambio | Resultado |
|---|---|---|
| `PATCH /admin/company-verifications/{id}/revocation` | Nuevo | `200` con la verificación en `REVOKED` |
| `GET /admin/company-verifications?status=` | Nuevo | `200` página de verificaciones, de la más antigua a la más reciente |

`GET /admin/company-verifications/pending` y `PATCH /admin/company-verifications/{id}` no cambian. `POST /me/company-verification` no cambia de forma: una solicitud `REVOKED` se reenvía igual que una `REJECTED`.

Errores nuevos: `VERIFICATION_NOT_REVOCABLE` (`409`, solo se revoca una verificación vigente). Los demás reutilizan el catálogo: `401 UNAUTHENTICATED`, `403 ACCESS_DENIED`, `404 VERIFICATION_REQUEST_NOT_FOUND`, `400 VALIDATION_FAILED` (motivo vacío) y `400 INVALID_PARAMETER` (`status` desconocido o paginación inválida).

### Estándares que aplican

- Contrato de la API (`api-contract`): ambos endpoints cumplen el sobre y la paginación en base de datos con orden por defecto, lista blanca de `sort` y sin parámetros opcionales hacia PostgreSQL. El código nuevo está en el catálogo (`ErrorCode` y `docs/api.md`).
- `docs/database-migrations.md`: una migración versionada para ampliar la restricción de estados.
- `docs/frontend_conventions.md`: `finalize()` en cada llamada (punto 12), errores junto a la acción (punto 13) y estados de carga (punto 11).
- Este change no define ni modifica estándares.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: estado `REVOKED`, revocación, listado por estado, nueva solicitud tras una revocación y las pantallas de moderación y de la empresa.
- `job-offers`: efecto de la revocación sobre las ofertas `JOB` activas y su recuperación al reverificarse.
- `moderation`: aviso a la empresa y registro de la revocación en el historial.

## Impact

- Backend: `CompanyVerificationStatus.REVOKED`, `CompanyVerification.revoke`, `CompanyVerificationService` (listado por estado), un servicio de revocación en `moderation.application` (verificación, rol, ofertas, aviso y auditoría en una transacción), `JobOffer.inactivate`, `JobOfferRepository` (ofertas `JOB` activas de una autora), un controlador administrativo, `ErrorCode.VERIFICATION_NOT_REVOCABLE`, y la migración `V10` (restricción de estados).
- Frontend: tipo y rótulos del estado en `auth-api.service.ts`, `AdminApiService`, `admin-company-verifications-page`, `company-verification-page`, `core/moderation/notice-labels.ts` y los rótulos de oferta.
- Documentación y scripts: `docs/api.md`, `docs/deploy-render.md` no (sin configuración), `scripts/e2e-api.ps1`.

## Configuración para producción

No requiere. La migración `V10` se aplica sola al desplegar.

## Fuera de alcance

- **Recuperar solas las ofertas al reverificarse:** hoy la empresa las guarda y moderación las aprueba. Restaurarlas automáticamente (con su causa y fecha de inactivación) es parte de `add-offer-lifecycle-expiration` (#32), que además cerrará las que pasen el plazo; ese change deberá incluir esta causa de inactivación.
- **Cerrar las postulaciones abiertas de las ofertas inactivadas:** se conservan. La empresa ya no ve teléfonos (`contactAvailable` depende de `VERIFIED`) y las ofertas dejan de recibir nuevas.
- **Ofertas `JOB` en `PENDING_REVIEW` de la empresa revocada:** no se tocan; se anota en `docs/TODO.md` que aprobar una oferta `JOB` de una cuenta sin rol `EMPLOYER` debería rechazarse.
- **Cerrar las sesiones de la empresa:** no hace falta; el servidor lee el rol de la cuenta al publicar o editar, y la cuenta sigue siendo válida como persona común.
- **Revocar a una cuenta con rol de moderación:** no hay regla especial.
