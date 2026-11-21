# Proposal

## Why

Quien publica no tiene dónde ver una de sus ofertas completa. El detalle `/offers/{id}` es público y solo existe para ofertas `ACTIVE` (`GET /offers/{offerId}` responde `404 OFFER_NOT_FOUND` para las demás), así que una oferta propia en revisión, rechazada, oculta o cerrada no se puede consultar: solo aparece como una fila en «Mis ofertas» (`/my-offers`) o se abre en el formulario de edición. Las postulaciones viven en otra pantalla (`/offers/{id}/applications`), cuyo enlace «← Volver a la oferta» lleva al detalle público y da 404 cuando la oferta está cerrada.

> Depende de `add-my-offers-page` (#34): cada fila de «Mis ofertas» enlazará a este detalle.

## What Changes

- Nueva página de detalle de la oferta propia, en modo solo lectura, accesible desde cada fila de «Mis ofertas» con el enlace «Ver detalle», para ofertas en cualquier estado:
  - **Información de la oferta:** todos los datos que registró la persona (tipo, categoría, título, descripción, responsabilidades, municipio, salario, dirección, correo empresarial), su estado, el motivo de revisión si existe y sus fechas.
  - **Postulaciones:** resumen de las postulaciones recibidas (total y por estado) y los postulantes, con acceso a la gestión que ya ofrece `/offers/{id}/applications`.
  - **Acciones:** las que permite el estado, reutilizando las existentes: «Editar», «Cerrar oferta (vacante cubierta)», «Ver publicación» (el detalle público, solo si está activa) y «Postulaciones».
- El enlace «← Volver a la oferta» de «Postulaciones recibidas» apunta a este detalle en lugar del detalle público.

## Capabilities

### New Capabilities

Ninguna prevista: el detalle propio es comportamiento de `job-offers`.

### Modified Capabilities

- `job-offers`: detalle de la oferta propia en cualquier estado y enlace desde «Mis ofertas».
- `job-applications`: resumen de postulaciones en el detalle propio y destino del enlace de vuelta de «Postulaciones recibidas».

## Estándares aplicables

- **Contrato de la API** (spec `api-contract`): si se agrega el endpoint del detalle propio, cumple el sobre `ApiResponse<T>`, `404 OFFER_NOT_FOUND` para ofertas ajenas o inexistentes (sin revelar que existen) y `401` sin sesión; se documenta en `docs/api.md` y se alinea `scripts/e2e-api.ps1`.
- **Convenciones de frontend** (`docs/frontend_conventions.md`): página en su carpeta con archivos externos, reutilización de `OffersApiService`, `ApplicationsApiService`, `core/offers/offer-labels.ts` y los componentes de `shared/ui`; puntos 11 a 13 (estados de carga, `finalize()` y ubicación de errores).
- **Formato HTML/CSS/SCSS** (Prettier, `openspec/config.yaml`).

## Endpoints

- **Posible nuevo:** `GET /offers/mine/{offerId}` (o equivalente), que devuelve la oferta propia en cualquier estado. Ver «Decisiones pendientes».
- Se reutilizan `GET /offers/{offerId}/applications`, `POST /offers/{offerId}/close` y `PATCH /offers/{offerId}` sin cambios.

## Impact

- Frontend: nueva página (por ejemplo `features/offers/pages/my-offer-detail`), ruta con sesión dentro del layout, enlace «Ver detalle» en `my-offers-page`, enlace de vuelta en `employer-applications-page`.
- Backend: solo si se decide el endpoint del detalle propio (controlador, servicio, prueba de contrato, `docs/api.md`, `scripts/e2e-api.ps1`).
- `docs/orden-de-implementacion.md`.

## Decisiones pendientes

- **Fuente de los datos:** un endpoint nuevo para una oferta propia por id, o reutilizar `GET /offers/mine` y buscar la oferta en la lista (como hace hoy la edición). El endpoint es más limpio y escala; la lista evita tocar el backend.
- **Ruta:** `/my-offers/{offerId}` (junto a «Mis ofertas») u otra.
- **Postulaciones dentro del detalle:** solo el resumen con enlace a `/offers/{id}/applications`, o la lista de postulantes embebida (y entonces, ¿se mueve allí la gestión de estados y el contacto, o se mantiene la página actual?).
- **Acciones disponibles:** confirmar el conjunto (editar, cerrar, ver publicación, postulaciones) y si en el futuro se suman las de otros changes (apelar, de `add-appeal-ui`; reactivar, de `add-offer-lifecycle-expiration`).
- **Orden:** después de `add-my-offers-page` (#34). No bloquea el hito A.
