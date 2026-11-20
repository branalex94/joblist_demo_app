# Design

## Context

- `AdminOfferReviewController` (`/api/admin/offers`, solo `ADMIN` y `MODERATOR`) expone `GET /pending`, que delega en `OfferService.pendingReview` y `JobOfferRepository.findAllByStatus(PENDING_REVIEW, pageable)` con orden `createdAt` ascendente y `id` de desempate (`PageRequests.resolve`), y `PATCH /{offerId}/review`. `AdminModerationController` expone `PATCH /api/admin/offers/{id}/moderation?action=` con `APPROVE`, `REJECT`, `HIDE`, `RESTORE` y `CLOSE`, motivo obligatorio (`@NotBlank`, máximo 1000) y `OFFER_STATE_INVALID` si el estado no admite la acción (`JobOffer.moderate`). Cada acción se audita y avisa al autor.
- `JobOffer.moderate` admite: `APPROVE` y `REJECT` solo desde `PENDING_REVIEW`; `HIDE` y `CLOSE` desde cualquier estado salvo `CLOSED` y `WITHDRAWN`; `RESTORE` solo desde `HIDDEN` o `REJECTED`. `ModerationService.moderateOffer` cierra además las postulaciones abiertas al ejecutar `CLOSE` (`add-offer-close-ui`).
- `OfferService.response` lee `author` y `category`, que son `LAZY`: hoy cada oferta de la página dispara consultas adicionales.
- `admin-offers-page` usa `AdminApiService.pendingOffers()` (`getAllPages` sobre `/pending`) y `reviewOffer` (`/review`), con un único motivo compartido para toda la lista. `AdminLinkComponent` ya decide la visibilidad de «Moderación» leyendo los roles de `GET /me` con `hasAdministrativeRole`.
- El único consumidor de `GET /admin/offers/pending` es esa pantalla, además del script e2e, `docs/api.md` y `OffersContractTest`.
- Ver proposal.md para las decisiones de producto.

## Goals / Non-Goals

**Goals:**
- Que el moderador vea todas las ofertas por estado y pueda actuar sobre cada una con las acciones que su estado admite.
- Una sola ruta de acción en la interfaz y un solo listado en el backend, sin duplicar el de pendientes.
- Que la interfaz nunca ofrezca una acción que el backend rechazaría por estado.

**Non-Goals:**
- Acciones masivas, búsqueda por texto y paginación visual en el panel (se mantiene `getAllPages`, como el resto de pantallas administrativas).
- Cambiar las reglas de `JobOffer.moderate`, los avisos o el historial.
- Retirar `PATCH /admin/offers/{id}/review`, que queda sin cambios aunque la interfaz deja de usarlo.

## Decisions

1. **Listado: `GET /api/admin/offers` en `AdminOfferReviewController`.** Parámetros `status` (`OfferStatus`, por defecto `PENDING_REVIEW` con `@RequestParam(defaultValue = ...)`, así nunca llega un nulo a la consulta) y `Pageable`. Un valor desconocido de `status` lo rechaza la conversión de tipos existente con `400` `INVALID_PARAMETER` y `details` del campo. Devuelve `ApiResponse<PageResponse<OfferResponse>>`, paginado en la base de datos con `JobOfferRepository.findAllByStatus`, orden por defecto `createdAt` ascendente con `id` de desempate (el de la cola actual: la oferta más antigua se revisa primero) y lista blanca de `sort` `createdAt`, `updatedAt` e `id`. `OfferService.pendingReview` pasa a `adminOffers(status, pageable)`. Alternativa: un orden por defecto distinto según el estado; descartada porque complica el contrato, y la pantalla ya pide `sort=createdAt,desc` en los estados que no son la cola.
2. **Retirar `GET /pending`.** Es un duplicado exacto del filtro por defecto y mantener dos rutas obliga a documentar y probar ambas. Se migran en el mismo change la pantalla, `scripts/e2e-api.ps1`, `docs/api.md` (la tabla de rutas y la de `sort`) y `OffersContractTest`. Backend y frontend se despliegan juntos, así que no hay clientes antiguos. Alternativa: conservarla como alias; descartada.
3. **Evitar el N+1 con `@EntityGraph(attributePaths = {"author", "category"})` en `findAllByStatus`.** Con listados de todos los estados la lectura perezosa de `author` y `category` multiplicaría las consultas. El `EntityGraph` en una consulta derivada paginada carga ambas relaciones con un solo `join fetch` y mantiene el `count` aparte. Una prueba de integración sobre PostgreSQL real lee `getAuthor().getFullName()` y `getCategory().getName()` fuera de toda transacción, lo que falla con `LazyInitializationException` si las relaciones no vinieron cargadas.
4. **Acciones: un solo endpoint, `PATCH /admin/offers/{id}/moderation?action=`.** Aprobar y rechazar también pasan por él (`APPROVE` y `REJECT`), de modo que la pantalla tiene un único método, `AdminApiService.moderateOffer(id, action, reason)`. `reviewOffer` y `pendingOffers` se retiran del servicio. Ningún `ErrorCode` nuevo: se reutilizan `OFFER_STATE_INVALID`, `OFFER_NOT_FOUND`, `INVALID_PARAMETER`, `VALIDATION_FAILED`, `UNAUTHENTICATED` y `ACCESS_DENIED`.
5. **Acciones por estado en un solo lugar: `moderationActionsFor(status)` en `core/admin/offer-moderation.ts`.** Función pura que devuelve, para cada estado, la lista de acciones con su etiqueta y variante, alineada con `JobOffer.moderate` pero más estricta a propósito (no ofrece `HIDE` ni `CLOSE` sobre ofertas pendientes o rechazadas, que el backend sí admite, porque esas decisiones son aprobar, rechazar o restaurar). La tabla está en el proposal y se prueba con un spec que recorre todos los estados. Alternativa: lógica en la plantilla; descartada por ser difícil de probar.
6. **Pantalla.** Se rediseña `admin-offers-page` (HTML y CSS con Prettier, estados y errores según `docs/frontend_conventions.md`):
   - `<select>` de estado con «Pendientes de revisión» (por defecto), «Activas», «Ocultas», «Rechazadas», «Inactivas» y «Cerradas». Cambiarlo recarga con `AdminApiService.offers(status)`, que usa `getAllPages` con `sort=createdAt,desc` salvo en las pendientes; la lista anterior se conserva mientras carga.
   - Cada tarjeta muestra categoría, municipio, tipo, título, autor, estado y motivo de la última decisión, y un `<details>` «Ver contenido» con descripción y responsabilidades, para que el moderador pueda juzgarla.
   - Las acciones salen de `moderationActionsFor`. Elegir una abre en la misma tarjeta un formulario con un `textarea` de motivo y «Confirmar» y «Cancelar» (una acción abierta a la vez, reemplaza el motivo compartido de la pantalla). `CLOSE` añade la advertencia «Las postulaciones abiertas pasarán a "Oferta cerrada".». Sin motivo no se envía y se muestra «Escribe el motivo de la decisión.».
   - Con la respuesta del servidor se reemplaza la oferta en la lista y, si su estado ya no coincide con el filtro, se quita. Durante la solicitud se deshabilitan los botones y la tarjeta muestra `app-loading-state`. Un error se muestra con el mensaje del servidor (`ApiFailure`) sin bloquear la pantalla ni mover la oferta.
7. **Enlace «Moderar»: `ModerateOfferLinkComponent` en `shared/ui/moderate-offer-link`.** Sigue el patrón de `AdminLinkComponent`: con sesión lee los roles de `GET /me` y muestra el enlace solo si `hasAdministrativeRole`; ocultarlo es comodidad, el control real lo hacen el servidor y `adminGuard`. Recibe `offerId` y enlaza a `/admin/offers` con `queryParams` `{ status: 'ACTIVE', offerId }`; el detalle público solo muestra ofertas activas. La pantalla de moderación lee los parámetros al abrirse: `status` solo si es un estado conocido y `offerId` solo si es un entero positivo; si no, los ignora. Con `offerId` muestra únicamente esa oferta, un aviso «Mostrando solo la oferta #N» y el botón «Ver todas las ofertas activas», que quita el enfoque. Alternativa: resaltar la tarjeta dentro de la lista completa; descartada porque exige desplazamiento y cargar toda la lista para una sola oferta.
8. **Motivo y fecha de la decisión: `decisionNoteFor(offer)` en `core/admin/offer-moderation.ts`.** Función pura que, a partir del estado y de `reviewReason`, devuelve el bloque de la tarjeta o `null`: `REJECTED` («Rechazada el», «Motivo del rechazo», tono rechazo), `HIDDEN` («Ocultada el», «Motivo de la ocultación», tono ocultación) y `CLOSED` («Cerrada el», «Motivo del cierre», tono cierre; sin motivo, «Cerrada por su autor»). Un motivo en otro estado se muestra como «Última decisión» con tono neutro y, sin motivo, no hay bloque. La fecha es `updatedAt`: un autor no puede editar una oferta rechazada, oculta ni cerrada, y cada acción de moderación y el cierre del autor la actualizan, así que es la fecha de la última decisión sin tocar el backend. Que una cerrada sin motivo es de su autor se sostiene porque la moderación siempre exige motivo y aprobar o restaurar lo limpian. La tarjeta lo dibuja con un `data-tone` y tres paletas de contraste suficiente (rojo para el rechazo, ámbar para la ocultación y gris azulado para el cierre), con un borde lateral y el texto de la decisión para no depender solo del color. Quién decidió queda fuera: vive en el historial de moderación.
9. **Formato.** Los HTML y CSS nuevos o tocados se formatean con Prettier (`npm run format` en `frontend`; el hook lo hace tras cada edición).

## Cumplimiento

- **Contrato de la API:** el endpoint nuevo declara `ApiResponse<PageResponse<OfferResponse>>`; colección paginada en la base de datos, orden por defecto `createdAt` ascendente con `id` de desempate, lista blanca de `sort` (`createdAt`, `updatedAt`, `id`), `status` siempre con valor (por defecto `PENDING_REVIEW`) sin parámetros opcionales nulos hacia la consulta, y errores `400` `INVALID_PARAMETER`, `401` `UNAUTHENTICATED` y `403` `ACCESS_DENIED`. `PATCH /moderation` no cambia y queda cubierto por contrato con todas sus acciones por estado.
- **Pruebas por archivo de lógica:** `OfferServiceTest`, una prueba de integración de `JobOfferRepository` con PostgreSQL real (Testcontainers; cada estado, paginación, orden y carga de relaciones), `OffersContractTest` y `ModerationContractTest`, y en el frontend `offer-moderation.spec.ts`, `admin-api.service.spec.ts`, `admin-offers-page.component.spec.ts`, el spec del enlace y el de `offer-detail-page`.
- **Documentación:** `docs/api.md` (ruta nueva, retirada de `/pending`, tabla de `sort`) y `scripts/e2e-api.ps1`.
- **Frontend:** `docs/frontend_conventions.md`; el sobre se lee solo en `ApiHttpService` y el interceptor; modelos y servicios de `core/*` alineados con sus specs.
- **Specs:** `moderation` (delta de este change). No se define ni modifica ningún estándar transversal.

## Risks / Trade-offs

- [`getAllPages` carga todas las ofertas de un estado, y «Cerradas» puede crecer sin límite] → La vista por defecto es la cola de pendientes; un tope de 50 páginas del helper evita cadenas infinitas. Si el volumen crece, se pasa el panel a paginación visual en un change aparte.
- [Dos moderadores actúan sobre la misma oferta] → El segundo recibe `409` `OFFER_STATE_INVALID`, que la pantalla muestra sin bloquearse.
- [`PATCH /review` queda sin uso en la interfaz] → Se conserva y documenta; retirarlo es una decisión aparte.
- [El enlace «Moderar» pide `GET /me` en cada detalle] → La llamada ya existe en el patrón de `AdminLinkComponent` y es de un solo registro; solo se hace con sesión.
- [La interfaz ofrece menos acciones que el backend admite (`HIDE` o `CLOSE` sobre pendientes o rechazadas)] → Es intencional; el backend las sigue admitiendo para otros llamadores.

## Migration Plan

1. Desplegar backend y frontend juntos: el frontend viejo pediría `/pending`, que deja de existir.
2. Sin migraciones de base de datos ni variables nuevas.
3. Reversión: volver a la versión anterior de ambos; el backend viejo conserva `/pending` y el nuevo frontend deja de funcionar con él, por eso van en conjunto.
