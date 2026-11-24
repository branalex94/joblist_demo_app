# Proposal

## Why

El detalle de la oferta (`/offers/{id}`) ofrece «Postularme» a **cualquier persona con sesión**, sin mirar quién es ni qué hizo antes:

- **Una cuenta de empresa** (rol `EMPLOYER`, que se concede al verificar la empresa) ve el botón y puede postularse a las ofertas de otras empresas. No tiene sentido: una empresa publica ofertas y busca trabajadores, no se postula. Hoy el servidor no lo impide.
- **La autora de la oferta** ve el botón en su propia publicación. El servidor la rechaza con `CANNOT_APPLY_TO_OWN_OFFER` (`409`), pero la interfaz ya conoce `authorId` y no lo usa.
- **Quien ya se postuló** vuelve a ver el botón, aunque su postulación esté aceptada, rechazada o en cualquier otro estado. El servidor rechaza el duplicado con `ALREADY_APPLIED` (`409`) y, si la oferta ya no está activa, con `OFFER_NOT_AVAILABLE`, pero la persona no ve su estado en la página y la interfaz sigue invitándola a hacer algo que no se puede. Tras postularse con éxito el botón también queda disponible, listo para fallar en el segundo clic.
- **Las ofertas de servicio** (`SERVICE`) se contactan por WhatsApp, no por postulación, y el botón aparece igual para quien tiene sesión.

En los tres últimos casos el servidor es la defensa, pero la pantalla da a entender que la acción es válida y solo se entera al fallar. En el primero ni siquiera hay defensa.

## What Changes

- **Una cuenta de empresa no se postula a ninguna oferta.** El servidor rechaza `POST /applications` de una cuenta con rol `EMPLOYER` con `403 EMPLOYER_CANNOT_APPLY`, leyendo el rol de la cuenta y no del token, de modo que verificar o revocar la empresa surte efecto al instante. En la interfaz, la empresa ve «Con una cuenta de empresa no puedes postularte. Las empresas publican ofertas y buscan trabajadores», con un enlace a «Buscar trabajadores», en lugar de «Postularme».
- **Quien publica no ve «Postularme» en su oferta.** En su lugar ve «Esta es tu oferta» con el enlace a sus postulaciones recibidas (`/offers/{id}/applications`). Este mensaje tiene prioridad sobre el de cuenta de empresa, porque es el más útil para ella.
- **Quien ya se postuló ve el estado de su postulación**, no el botón: «Ya te postulaste · Estado: Aceptada» (con el rótulo del estado) y el enlace a «Mis postulaciones». Esto vale para todos los estados. Al postularse con éxito la página pasa a este mismo estado, en lugar de dejar el botón disponible.
- **Las ofertas `SERVICE` no ofrecen «Postularme»**: su vía es «Ver contacto».
- **Nueva consulta para saber si ya hay postulación:** `GET /applications/mine` acepta el filtro opcional `offerId` y devuelve la página con la postulación de la persona a esa oferta (vacía si no hay). El detalle la usa en lugar de recorrer todas las páginas de «Mis postulaciones».
- La regla de unicidad no cambia: una persona tiene como máximo una postulación por oferta, en cualquier estado (restricción única existente).
- **Una cuenta de empresa no ve «Mis postulaciones».** La cabecera no ofrece el enlace, el dashboard no muestra la sección de postulaciones y la ruta `/my-applications` redirige al inicio. Es solo comportamiento de interfaz: `GET /applications/mine` no cambia, y si la cuenta pierde el rol vuelve a verlo todo, con su historial intacto.

### Endpoints (cumplen el contrato de la API: sobre `ApiResponse<T>`, errores con `code` estable)

| Método y ruta | Cambio | Resultado |
|---|---|---|
| `POST /applications` | Rechaza las cuentas con rol `EMPLOYER` | `201` como hasta ahora; `403 EMPLOYER_CANNOT_APPLY` con `data` null |
| `GET /applications/mine?offerId=` | Se agrega el filtro opcional `offerId` | `200` página de postulaciones propias; con `offerId`, las de esa oferta (0 o 1) |

Errores nuevos: `EMPLOYER_CANNOT_APPLY` (`403`). Los demás de `POST /applications` no cambian. En `GET /applications/mine`, un `offerId` no numérico o menor que 1 es `400 INVALID_PARAMETER` y sin sesión `401 UNAUTHENTICATED`.

### Estándares que aplican

- Contrato de la API (`api-contract`): ambos endpoints cumplen el sobre; el error nuevo está en el catálogo (`ErrorCode` y `docs/api.md`); el filtro usa dos consultas derivadas distintas para no pasar un nulo sin tipo a PostgreSQL.
- `docs/frontend_conventions.md`: `finalize()` en cada llamada (punto 12), estados de carga con texto contextual (punto 11), reutilizar componentes y servicios (punto 7: `ReporterAccountService` ya expone el id de la cuenta y `applicationStatusLabel` ya rotula los estados).
- Este change no define ni modifica estándares.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-applications`: una cuenta de empresa no se postula, la consulta de postulaciones propias por oferta y las reglas de la interfaz del detalle sobre cuándo se ofrece postularse. La pantalla «Mis postulaciones» no se ofrece a una cuenta de empresa.
- `home-dashboards`: la cabecera y el dashboard de una cuenta de empresa no ofrecen «Mis postulaciones».

> **Depende de `add-moderation-notices-ui` (#14):** ambos modifican los requisitos «Dashboard de usuario» y «Navegación global» de `home-dashboards`. Este change parte del texto que deja #14, así que #14 se archiva primero, para que sus cambios ya estén en el spec vigente.

## Impact

- Backend: `ErrorCode.EMPLOYER_CANNOT_APPLY`, `JobApplicationService.apply` (carga la cuenta con sus roles) y `ownApplications`, `JobApplicationController` (parámetro `offerId`), `JobApplicationRepository` (`findAllByApplicant_IdAndOffer_Id`). Sin migraciones.
- Frontend: `applications-api.service.ts` (`mineForOffer`), `ReporterAccountService` (expone si la cuenta es de empresa), `offer-detail-page` (estado de la acción de postular), `app-header` (enlace «Mis postulaciones»), `user-dashboard` (sección de postulaciones), un guard para `/my-applications` en `app.routes.ts` y sus specs.
- Pruebas existentes: las que postulan con una cuenta de empresa se ajustan para postular con una cuenta común.
- Documentación y scripts: `docs/api.md` (`POST /applications`, `GET /applications/mine` y el catálogo de errores) y `scripts/e2e-api.ps1`.

## Configuración para producción

No requiere.

## Fuera de alcance

- **Postularse de nuevo tras retirar la postulación.** El spec dice «sin que la postulación previa haya sido retirada», pero el servidor ya lo impide para cualquier estado (restricción única) y ninguna pantalla permite retirar una postulación. Se deja anotado en `docs/TODO.md` y no se cambia aquí.
- **Rechazar en el servidor las postulaciones a ofertas `SERVICE`.** Hoy el servidor las acepta por la API; este change solo deja de ofrecerlas en la interfaz. Se anota en `docs/TODO.md`.
