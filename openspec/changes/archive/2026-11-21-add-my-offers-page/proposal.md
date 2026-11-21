# Proposal

## Why

La gestión de las ofertas propias vive como sección «Tus ofertas» al final del formulario de `/publish-offer`, debajo de todos sus campos y oculta mientras se edita una oferta. La cabecera solo ofrece «Publicar oferta», que suena a crear, y el enlace «Ver todas mis ofertas →» del dashboard de usuario lleva a un formulario vacío. Quien publica (una empresa o una persona que ofrece un servicio) no encuentra dónde ver y gestionar lo que ya publicó. Además, tres changes pendientes (`add-moderation-notices-ui`, `add-appeal-ui` y `add-offer-lifecycle-expiration`) agregan cosas a «mis ofertas», y sin una página propia acumularían en el formulario dos responsabilidades distintas.

> Depende de `add-public-and-user-dashboards` (archivado antes de implementar este change: modifica su capability `home-dashboards`) y conviene después de `fix-offer-form-error-handling`, que corrige el mismo formulario.

## Decisiones confirmadas

- **Página propia `/my-offers`, «Mis ofertas»:** concentra la consulta y la gestión de las ofertas publicadas; `/publish-offer` queda solo como formulario de publicación y edición.
- **Solo frontend:** se usa `GET /offers/mine` tal como está. El número de postulaciones por oferta y el filtro por estado en el servidor quedan fuera (exigirían cambiar el contrato de la API) y pueden proponerse después.
- **Filtro por estado en el cliente:** la página ya carga la lista completa; el filtro se aplica sobre ella.
- **El motivo de revisión se conserva tal como está:** «Tus ofertas» ya mostraba `reviewReason` como «Motivo: …» y la página nueva lo mantiene, sin cambios; distinguir la acción (rechazo u ocultamiento) y enlazarla con el aviso es alcance de `add-moderation-notices-ui`.

## What Changes

- Nueva ruta `/my-offers` (con sesión, dentro del layout) con la lista de ofertas propias, su estado, un filtro por estado y las acciones que hoy ofrece «Tus ofertas»: «Editar», «Postulaciones» y «Cerrar oferta (vacante cubierta)» con su confirmación en la misma página. Con estado de carga, estado vacío (con enlace a publicar) y error.
- `/publish-offer` deja de mostrar «Tus ofertas»; tras publicar o editar con éxito, el mensaje ofrece el enlace «Ver mis ofertas».
- La cabecera ofrece «Mis ofertas» junto a «Publicar oferta».
- El dashboard de usuario enlaza «Ver todas mis ofertas →» a `/my-offers`.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: nueva página «Mis ofertas»; el cierre de oferta y el acceso a las postulaciones pasan de la sección «Tus ofertas» a esa página; el formulario de publicación deja de listar las ofertas propias.
- `home-dashboards`: el enlace de la sección de ofertas del dashboard de usuario apunta a `/my-offers`, y la navegación global incluye «Mis ofertas» y la ruta `/my-offers`.

## Estándares aplicables

- **Convenciones de frontend** (`docs/frontend_conventions.md`): pantalla en su propia carpeta con `.ts`, `.html` y `.css`; reutilización de `OffersApiService`, `app-card`, `app-button`, `app-badge` y los estados de carga y error; punto 11 (estados de carga), punto 12 (`finalize()` en las suscripciones nuevas y movidas) y punto 13 donde aplique.
- **Contrato de la API** (spec `api-contract`): no se agregan ni modifican endpoints.
- **Formato HTML/CSS/SCSS** (Prettier, `openspec/config.yaml`).
- Este change no define ni modifica ningún estándar.

## Endpoints

- **Ninguno nuevo ni modificado.** Se consumen `GET /offers/mine` y `POST /offers/{offerId}/close` sin cambios. `scripts/e2e-api.ps1` y `docs/api.md` no cambian.

## Impact

- Frontend: nueva página en `features/offers/pages/my-offers`; `app.routes.ts`; `core/layout/app-header`; `features/home/components/user-offers-section`; `features/offers/pages/publish-offer` (se retira «Tus ofertas», su lógica de cierre y sus pruebas, que pasan a la página nueva).
- Backend: ninguno.
- `docs/orden-de-implementacion.md`: registrar el change en la Ola 2 (hito A), después de `fix-offer-form-error-handling`, y anotar que `add-moderation-notices-ui`, `add-appeal-ui` y `add-offer-lifecycle-expiration` trabajan sobre `/my-offers`.

## Configuración para producción

No requiere.
