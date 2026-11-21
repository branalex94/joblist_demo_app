# Tasks

## 1. Rótulos de oferta compartidos

- [x] 1.1 Crear `core/offers/offer-labels.ts` con `offerStatusLabel` (solo `CLOSED` → «Vacante cerrada») y `offerTypeLabel` («Empleo», «Servicio»), con `offer-labels.spec.ts`; hacer que `features/home/home-labels.ts` y `publish-offer-page` usen la versión compartida en lugar de las suyas; verificar con `offer-labels.spec.ts`, `user-offers-section.component.spec.ts` y `publish-offer-page.component.spec.ts`.

## 2. Página «Mis ofertas»

- [x] 2.1 Crear `features/offers/pages/my-offers` (`MyOffersPageComponent` con `.ts`, `.html`, `.css` y `.spec.ts`): carga con `OffersApiService.mine()` y `finalize()`, lista de tarjetas con título, tipo, estado y municipio, estados de carga, vacío (con «Publicar oferta» a `/publish-offer`) y error, y las acciones «Editar» y «Postulaciones» según el estado; formatear con Prettier; verificar con `my-offers-page.component.spec.ts` (lista en el orden recibido, vacío, carga con `aria-busy`, error que apaga la carga, «Editar» solo si no está cerrada, «Postulaciones» solo si está activa o cerrada) y `npm run format:check`.
- [x] 2.2 Mover a la página nueva la confirmación y el cierre de ofertas (`confirmingCloseId`, `closingId`, `closeError`, `askToClose`, `cancelClose`, `confirmClose`, con su marcado y CSS), apagando los indicadores con `finalize()`, y mover las pruebas del `describe('closing an own offer')` de `publish-offer-page.component.spec.ts` a `my-offers-page.component.spec.ts`; formatear con Prettier; verificar con `my-offers-page.component.spec.ts` (las mismas expectativas que antes: confirmación, cancelación, cierre con «Vacante cerrada», carga durante el cierre, error junto a la oferta, sin cierre para ofertas no activas).
- [x] 2.3 Agregar el filtro por estado (`statusFilter`, `statuses` y `visibleOffers` con signals; desplegable con «Todas» y los estados presentes; mensaje «No tienes ofertas con este estado.» con «Ver todas»); formatear con Prettier; verificar con `my-offers-page.component.spec.ts` (filtrar no envía solicitudes, «Todas» restaura la lista, los estados ofrecidos son solo los presentes, cerrar la última oferta activa con el filtro «ACTIVE» muestra el mensaje y «Ver todas» vuelve a la lista completa).
- [x] 2.4 Registrar la ruta `my-offers` como hija del layout en `app.routes.ts` con `authGuard` y el título «Mis ofertas»; verificar con `app.routes.spec.ts` (la ruta está dentro del layout, exige sesión y tiene su título) y `ng build`.

## 3. Formulario y navegación

- [x] 3.1 Retirar de `publish-offer-page` la sección «Tus ofertas», `ownOffers`, `loadOwnOffers()` y sus estilos, conservando la búsqueda con `mine()` para precargar la edición, y agregar al mensaje de éxito el enlace «Ver mis ofertas» a `/my-offers`; formatear con Prettier; verificar con `publish-offer-page.component.spec.ts` (al publicar no se consulta `GET /offers/mine` ni se muestra la lista; en edición se precarga la oferta; el éxito incluye el enlace) y `npm run format:check`.
- [x] 3.2 Agregar «Mis ofertas» (`/my-offers`) a la cabecera después de «Publicar oferta» y cambiar el enlace «Ver todas mis ofertas →» de `user-offers-section` a `/my-offers`; formatear con Prettier; verificar con `app-header.component.spec.ts` (el enlace aparece solo con sesión) y `user-offers-section.component.spec.ts` (el enlace apunta a `/my-offers` y el estado vacío sigue en `/publish-offer`).

## 4. Documentación y verificación final

- [x] 4.1 Registrar `add-my-offers-page` en `docs/orden-de-implementacion.md` (Ola 2, hito A, después de `fix-offer-form-error-handling`, con dependencia dura de `add-public-and-user-dashboards` archivado) y anotar en las filas de `add-moderation-notices-ui`, `add-appeal-ui` y `add-offer-lifecycle-expiration` que su «mis ofertas» es `/my-offers`; actualizar las menciones de «mis ofertas» en `publish-offer-page` de los proposals de esos tres changes; verificar releyendo los documentos.
- [ ] 4.2 Ejecutar `ng test` y `ng build` (desarrollo y producción) sin pruebas omitidas, `npm run format:check` sin archivos pendientes y la suite del backend sin cambios, y comprobar que no se modificó ningún controlador; recorrer en el navegador `/my-offers` con Dev Completo (lista, filtro, editar, postulaciones, cerrar y cancelar), con Dev Vacío (estado vacío), la cabecera en escritorio y a 600 px o menos, y `/publish-offer` sin la lista y con el enlace tras guardar.

## Workflow follow-up

- Antes de implementar: archivar `add-public-and-user-dashboards` (crea el spec `home-dashboards`, que este change modifica).
- Archivar con `/opsx:archive` cuando se aprueben las pruebas; sincroniza `job-offers` y `home-dashboards`.
