# Proposal

## Why

El detalle de la oferta (`/offers/{id}`) ofrece «Postularme» a **cualquier persona con sesión**, sin mirar quién es ni qué hizo antes:

- **La autora de la oferta** ve el botón en su propia publicación. El servidor la rechaza con `CANNOT_APPLY_TO_OWN_OFFER` (`409`), pero la interfaz ya conoce `authorId` y no lo usa.
- **Quien ya se postuló** vuelve a ver el botón, aunque su postulación esté aceptada, rechazada o en cualquier otro estado. El servidor rechaza el duplicado con `ALREADY_APPLIED` (`409`) y, si la oferta ya no está activa, con `OFFER_NOT_AVAILABLE`, pero la persona no ve su estado en la página y la interfaz sigue invitándola a hacer algo que no se puede. Tras postularse con éxito el botón también queda disponible, listo para fallar en el segundo clic.
- **Las ofertas de servicio** (`SERVICE`) se contactan por WhatsApp, no por postulación, y el botón aparece igual para quien tiene sesión.

El servidor es la defensa, pero la pantalla da a entender que la acción es válida y solo se entera al fallar. Es más grave con quien publica: una empresa no tiene por qué ver «Postularme» en su propia oferta.

## What Changes

- **Quien publica no ve «Postularme» en su oferta.** En su lugar ve «Esta es tu oferta» con el enlace a sus postulaciones recibidas (`/offers/{id}/applications`).
- **Quien ya se postuló ve el estado de su postulación**, no el botón: «Ya te postulaste · Estado: Aceptada» (con el rótulo del estado) y el enlace a «Mis postulaciones». Esto vale para todos los estados. Al postularse con éxito la página pasa a este mismo estado, en lugar de dejar el botón disponible.
- **Las ofertas `SERVICE` no ofrecen «Postularme»**: su vía es «Ver contacto».
- **Nueva consulta para saber si ya hay postulación:** `GET /applications/mine` acepta el filtro opcional `offerId` y devuelve la página con la postulación de la persona a esa oferta (vacía si no hay). El detalle la usa en lugar de recorrer todas las páginas de «Mis postulaciones».
- La regla de unicidad no cambia: una persona tiene como máximo una postulación por oferta, en cualquier estado (restricción única existente). La interfaz solo deja de contradecirla.

### Endpoints (cumplen el contrato de la API: sobre `ApiResponse<T>`, errores con `code` estable)

| Método y ruta | Cambio | Resultado |
|---|---|---|
| `GET /applications/mine?offerId=` | Se agrega el filtro opcional `offerId` | `200` página de postulaciones propias; con `offerId`, las de esa oferta (0 o 1) |

Sin errores nuevos. `offerId` no numérico o menor que 1 es `400 INVALID_PARAMETER`; sin sesión, `401 UNAUTHENTICATED`. `POST /applications` no cambia.

### Estándares que aplican

- Contrato de la API (`api-contract`): el filtro cumple el sobre y la paginación; la consulta con y sin `offerId` usa dos consultas derivadas distintas para no pasar un nulo sin tipo a PostgreSQL.
- `docs/frontend_conventions.md`: `finalize()` en cada llamada (punto 12), estados de carga con texto contextual (punto 11), reutilizar componentes y servicios (punto 7: `ReporterAccountService` ya expone el id de la cuenta y `applicationStatusLabel` ya rotula los estados).
- Este change no define ni modifica estándares.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-applications`: la consulta de postulaciones propias por oferta y las reglas de la interfaz del detalle sobre cuándo se ofrece postularse.

## Impact

- Backend: `JobApplicationController` (parámetro `offerId`), `JobApplicationService.ownApplications`, `JobApplicationRepository` (`findAllByApplicant_IdAndOffer_Id`). Sin migraciones ni códigos de error nuevos.
- Frontend: `applications-api.service.ts` (`mineForOffer`), `offer-detail-page` (estado de la acción de postular) y sus specs.
- Documentación y scripts: `docs/api.md` (`GET /applications/mine`) y `scripts/e2e-api.ps1`.

## Configuración para producción

No requiere.

## Fuera de alcance

- **Impedir que una cuenta con rol `EMPLOYER` se postule a ofertas de otras empresas.** Es una decisión de producto: una persona cuya empresa se verifica (por ejemplo, un independiente con RUT) dejaría de poder buscar empleo con esa cuenta. Este change solo cubre la propia oferta; si se decide lo otro, va en un change aparte con su regla en el servidor.
- **Postularse de nuevo tras retirar la postulación.** El spec dice «sin que la postulación previa haya sido retirada», pero el servidor ya lo impide para cualquier estado (restricción única) y no hay forma de retirar una postulación desde la interfaz. Se deja anotado en `docs/TODO.md` y no se cambia aquí.
- **Rechazar en el servidor las postulaciones a ofertas `SERVICE`.** Hoy el servidor las acepta por la API; este change solo deja de ofrecerlas en la interfaz. Se anota en `docs/TODO.md`.
