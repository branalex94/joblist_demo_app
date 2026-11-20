# Proposal

## Why

La sección 8E incluye ocultar, restaurar y cerrar publicaciones. El backend lo soporta (`PATCH /api/admin/offers/{id}/moderation` con `HIDE`, `RESTORE` y `CLOSE`), pero `admin-offers-page` solo lista las ofertas pendientes y permite aprobar o rechazar. Es un fallo de diseño: al aprobarse, una oferta sale de la única cola que ve el moderador y ya no puede ocultarla ni cerrarla desde la interfaz aunque la considere inviable o sospechosa, y una oferta oculta tampoco se ve para restaurarla. Como el piloto (hito A) modera con esta pantalla, retirar una oferta publicada es un requisito mínimo de moderación, no una mejora posterior.

## Decisiones confirmadas

- El panel administrativo lista **todas** las ofertas, con filtro por estado; la vista por defecto es `PENDING_REVIEW`, para no perder la cola de trabajo.
- Las acciones que ofrece la interfaz coinciden con las que el backend admite (`JobOffer.moderate`) y dependen del estado de la oferta:

  | Estado de la oferta | Acciones del moderador |
  |---|---|
  | `PENDING_REVIEW` | Aprobar, rechazar |
  | `ACTIVE` | Ocultar, cerrar |
  | `HIDDEN` | Restaurar, cerrar |
  | `REJECTED` | Restaurar |
  | `INACTIVE` | Ocultar, cerrar |
  | `CLOSED`, `WITHDRAWN` | Ninguna |

- Ocultar, restaurar y cerrar exigen un motivo, como ya exige el backend, y quedan en el historial de moderación.
- Cerrar una oferta desde moderación cierra también sus postulaciones abiertas: lo hace el backend (`add-offer-close-ui`) y la interfaz solo lo advierte en la confirmación.
- El detalle público de una oferta ofrece un enlace «Moderar» visible solo para `MODERATOR` y `ADMIN`, que abre esa oferta en el panel administrativo.
- La interfaz usa un solo endpoint para las cinco acciones, `PATCH /api/admin/offers/{id}/moderation?action=`, que ya admite `APPROVE`, `REJECT`, `HIDE`, `RESTORE` y `CLOSE`.
- `GET /api/admin/offers/pending` se retira: el nuevo listado con su estado por defecto `PENDING_REVIEW` lo reemplaza, y su único consumidor es esta pantalla (se migran la pantalla, el script e2e, la documentación y las pruebas en el mismo change). `PATCH /api/admin/offers/{id}/review` no se toca.
- El moderador ve el contenido de la oferta (descripción y responsabilidades) en la tarjeta para poder juzgarla antes de actuar.
- Las ofertas rechazadas, ocultas o cerradas muestran en la tarjeta un bloque destacado con la decisión, su fecha y el motivo con una etiqueta propia («Motivo del rechazo», «Motivo de la ocultación», «Motivo del cierre»), con un tono de color distinto para cada una. Una cerrada sin motivo se rotula «Cerrada por su autor». La fecha es la última actualización de la oferta; no hay cambios en el backend.
- Este change forma parte del hito A: se implementa antes de `add-public-and-user-dashboards`.

## What Changes

- Nuevo endpoint administrativo de listado de ofertas por estado, paginado (hoy solo existe `GET /api/admin/offers/pending`).
- `admin-offers-page` pasa a listar todas las ofertas con un filtro por estado y muestra, por oferta, las acciones de la tabla anterior; las de ocultar, restaurar y cerrar piden el motivo en la misma tarjeta, con confirmación integrada, estado de carga y error sin bloquear la pantalla.
- El enlace «Moderar» en el detalle de la oferta, solo para cuentas con rol `MODERATOR` o `ADMIN`.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: listado administrativo completo de ofertas por estado y escenarios de interfaz de las acciones de moderación.

## Estándares aplicables

- **Contrato de la API** (spec `api-contract` y `openspec/config.yaml`): el endpoint nuevo devuelve `ApiResponse<PageResponse<OfferResponse>>`, con orden por defecto y lista blanca de `sort`, paginado en la base de datos y rechazo `400` `INVALID_PARAMETER` de un estado o un orden desconocido.
- **Convenciones de frontend** (`docs/frontend_conventions.md`): estado de carga con texto contextual, acciones deshabilitadas durante la solicitud y errores sin bloquear la pantalla.
- **Formato HTML/CSS/SCSS** (Prettier, `openspec/config.yaml`).
- Este change no define ni modifica ningún estándar.

## Endpoints

- **Nuevo:** `GET /api/admin/offers?status=&page=&size=&sort=`, solo `MODERATOR` y `ADMIN`. Sin `status` devuelve las `PENDING_REVIEW`. Errores: `401` `UNAUTHENTICATED`, `403` `ACCESS_DENIED`, `400` `INVALID_PARAMETER` (estado, orden o paginación inválidos). Cumple el contrato de la API.
- **Sin cambios:** `PATCH /api/admin/offers/{id}/review` y `PATCH /api/admin/offers/{id}/moderation?action=`.
- **Retirado:** `GET /api/admin/offers/pending`, reemplazado por el nuevo listado.

## Impact

- Backend: `AdminOfferReviewController` (listado paginado por estado), `OfferService` y `JobOfferRepository` (consulta por estado paginada en la base de datos, sin parámetros opcionales nulos).
- Frontend: `admin-offers-page`, `admin-api.service.ts` (listado y acción de moderación), `offer-detail-page` (enlace «Moderar» según los roles de `GET /me`).
- `docs/api.md`, `scripts/e2e-api.ps1`, `docs/TODO.md` y `docs/orden-de-implementacion.md`.

## Configuración para producción

No requiere.

## Fuera de alcance

- Acciones masivas sobre varias ofertas a la vez.
- Búsqueda de texto dentro del panel administrativo.
- Cierre automático de ofertas `INACTIVE` (`add-offer-lifecycle-expiration`).

## Pendientes

Ninguno que bloquee la implementación; el mecanismo exacto del enlace «Moderar» se fija en el diseño.
