# Design

## Context

- `PublishOfferPageComponent` mezcla dos responsabilidades: el formulario y, debajo, la sección «Tus ofertas» (`ownOffers`, `loadOwnOffers()` con `OffersApiService.mine()`, y el cierre con `confirmingCloseId`, `closingId`, `closeError`, `askToClose`, `cancelClose` y `confirmClose`). La sección solo se muestra si no se está editando y hay al menos una oferta. Su `describe('closing an own offer')` en `publish-offer-page.component.spec.ts` prueba el cierre.
- `OffersApiService.mine()` usa `getAllPages` sobre `GET /offers/mine` (ordenado por `createdAt` descendente con `id` de desempate). `OwnOffer` trae `type`, `status`, `municipality`, `reviewReason` y lo demás.
- Rótulos de estado: `offerStatusLabel` existe dos veces, en `publish-offer-page` y en `features/home/home-labels.ts`, y solo traduce `CLOSED` («Vacante cerrada»); el resto lo traducirá `localize-domain-labels` (#30).
- La cabecera (`core/layout/app-header`) define sus enlaces en un arreglo; las rutas con layout son hijas de `AppShellComponent` en `app.routes.ts`.
- Pantalla de referencia para una lista propia: `features/applications/pages/my-applications`.
- Ver proposal.md para la motivación y specs para el comportamiento.

## Goals / Non-Goals

**Goals:**
- Una pantalla dedicada a gestionar las ofertas propias, que reciba después los changes que trabajan sobre «mis ofertas».
- Un formulario de publicación con una sola responsabilidad.

**Non-Goals:**
- Cambios en el backend, conteo de postulaciones o filtro en el servidor.
- Cambiar cómo se muestra el motivo de revisión: se conserva el «Motivo: …» que ya mostraba «Tus ofertas»; distinguir la acción y enlazar el aviso es de `add-moderation-notices-ui`. Tampoco se apela (`add-appeal-ui`).
- Traducir los estados distintos de `CLOSED` (`localize-domain-labels`).
- Paginar la lista en la interfaz: la cantidad de ofertas por persona es pequeña en el piloto y la página ya pide todas con `getAllPages`.

## Decisions

1. **`MyOffersPageComponent` en `features/offers/pages/my-offers`.** Componente de ruta con `.ts`, `.html`, `.css` y `.spec.ts`. Ruta hija del layout `{ path: 'my-offers', canActivate: [authGuard], title: 'Mis ofertas' }`; no comparte prefijo con `offers/:id`, así que su posición en la lista no importa. Carga con `OffersApiService.mine()` y apaga `loading` con `finalize()` (punto 12). *Alternativa descartada:* dejar la lista en `publish-offer-page` y solo reordenarla; mantiene las dos responsabilidades.

2. **Se mueve la lógica de cierre tal como está.** `confirmingCloseId`, `closingId`, `closeError` y los tres métodos pasan a la página nueva sin cambiar su comportamiento; el error del cierre se sigue mostrando junto a la oferta afectada. Las pruebas del `describe('closing an own offer')` se mueven a `my-offers-page.component.spec.ts`, adaptadas al nuevo componente, y se borran de `publish-offer-page`. La suscripción del cierre ya apaga sus indicadores en `next` y `error`; al moverla se pasa a `finalize()` para cumplir el punto 12.

3. **Filtro por estado en el cliente con signals.** `statusFilter = signal<OfferStatus | 'ALL'>('ALL')`, `statuses = computed(...)` con los estados presentes en la lista (en el orden en que aparecen por primera vez) y `visibleOffers = computed(...)`. Un `<select>` con «Todas» y esos estados, rotulados con `offerStatusLabel`. Si tras un cierre el estado elegido ya no tiene ofertas, la página muestra el mensaje «No tienes ofertas con este estado.» y el botón «Ver todas», en lugar de cambiar el filtro por su cuenta. *Alternativa descartada:* pestañas fijas por estado; con los rótulos todavía en inglés y siete estados posibles, un desplegable con solo los presentes es más claro.

4. **Rótulos en un solo lugar.** `offerStatusLabel` se mueve a `core/offers/offer-labels.ts` (con su `.spec.ts`), y lo usan la página nueva, `features/home/home-labels.ts` (que lo reexporta o lo importa) y, si aún lo necesita, el formulario. Así #30 traduce en un solo sitio. El tipo de oferta se rotula «Empleo» o «Servicio», como en el formulario.

5. **Cada oferta como `app-card`** con título, rótulos de tipo y estado (`app-badge`), municipio y las acciones según el estado: «Editar» si no está cerrada, «Postulaciones» si está activa o cerrada y «Cerrar oferta (vacante cubierta)» si está activa, con la confirmación en la misma tarjeta. Se reutiliza el marcado y el CSS de «Tus ofertas».

6. **El formulario queda solo.** `publish-offer-page` deja de llamar a `loadOwnOffers()` y de pintar la sección, y se retiran `ownOffers`, la lógica de cierre y sus estilos; la edición sigue buscando la oferta con `mine()` para precargar el formulario. El mensaje de éxito agrega el enlace «Ver mis ofertas» (`routerLink="/my-offers"`). *Alternativa descartada:* navegar a `/my-offers` tras guardar; cambiaría el comportamiento recién definido por `fix-offer-form-error-handling` (éxito junto al botón) y obligaría a llevar el mensaje entre rutas.

7. **Navegación.** La cabecera agrega `{ label: 'Mis ofertas', path: '/my-offers' }` después de «Publicar oferta». La sección de ofertas del dashboard de usuario cambia el enlace «Ver todas mis ofertas →» a `/my-offers`; su estado vacío sigue enlazando a `/publish-offer`.

## Cumplimiento

- **`docs/frontend_conventions.md`:** pantalla en su carpeta con archivos externos; reutiliza `OffersApiService`, `app-card`, `app-button`, `app-badge`, `app-loading-state` y `app-error-state`; punto 11 (carga, vacío y error, acción de cierre deshabilitada durante la solicitud); punto 12 (`finalize()` en la carga y el cierre); el punto 13 no aplica porque la página no tiene formulario de envío, salvo la confirmación de cierre, cuyo error ya se muestra junto a la oferta.
- **Contrato de la API:** sin endpoints nuevos ni modificados; el sobre se lee solo en `ApiHttpService`.
- **Pruebas:** `my-offers-page.component.spec.ts`, `offer-labels.spec.ts` y los specs actualizados de `publish-offer-page`, `app-header`, `user-offers-section` y `app.routes`.
- **Specs:** `job-offers` (página, filtro, formulario sin listado y los dos requisitos de cierre y postulaciones) y `home-dashboards` (dashboard de usuario y navegación global).
- **Formato:** Prettier sobre todo HTML y CSS nuevo o tocado.
- No se define ni modifica ningún estándar.

## Risks / Trade-offs

- [Mover el cierre puede romper un comportamiento ya archivado (`add-offer-close-ui`)] → Las pruebas existentes se mueven con la lógica y deben pasar sin cambiar sus expectativas, salvo el componente que montan.
- [Rótulos de estado en inglés en el filtro hasta #30] → Es el mismo rótulo que hoy muestra «Tus ofertas»; centralizarlo en `core/offers/offer-labels.ts` deja a #30 un solo lugar que traducir.
- [Una persona con muchas ofertas tendría una página larga] → Fuera del piloto; si ocurre, se agrega paginación con `GET /offers/mine?page=` sin cambiar el contrato.
- [La spec `home-dashboards` aún no existe en `openspec/specs`] → Archivar `add-public-and-user-dashboards` antes de implementar este change; sin eso el archivo de este change rechazaría su delta.
