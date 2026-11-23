# Tasks

## 1. Backend: ids del autor y del postulante

- [x] 1.1 Agregar `authorId` a `PublicOfferResponse` y rellenarlo en `OfferService.publicResponse`; verificar con `OfferServiceTest` (el detalle y los listados traen `authorId`) y con `OffersContractTest` contra PostgreSQL real (`GET /offers/{offerId}` y `GET /offers` con `authorId` numérico igual al de `GET /offers/mine`, sin teléfono ni dirección, `404 OFFER_NOT_FOUND` de una oferta inactiva sin autor, `400 INVALID_PARAMETER` con un `sort` inválido, sobre completo)
- [x] 1.2 Agregar `applicantId` a `EmployerApplicationResponse` y rellenarlo en `JobApplicationService.employerResponse` (sirve a la lista y al cambio de estado); verificar con `JobApplicationServiceTest` y `ApplicationsContractTest` (la lista y `PATCH .../status` traen el mismo `applicantId`, ninguna trae teléfono, `404 OFFER_NOT_FOUND` para una cuenta ajena, `401 UNAUTHENTICATED` sin sesión)
- [x] 1.3 Alinear el frontend con los dos campos: `authorId` en `PublicOffer` (`OwnOffer` lo hereda) y `applicantId` en `EmployerApplication`, y sus specs y fixtures; verificar con `ng test` y `ng build`
- [x] 1.4 Documentar en `docs/api.md` los dos campos nuevos en las cuatro respuestas (`GET /offers`, `GET /offers/{offerId}`, `GET /offers/{offerId}/applications` y `PATCH /applications/{applicationId}/status`) y verificar los ids en `scripts/e2e-api.ps1` (`authorId` en la oferta pública igual al de la oferta propia; `applicantId` en la lista de la empresa); verificar ejecutando el script contra Compose

## 2. Frontend: servicios de reportes y de la cuenta

- [x] 2.1 Crear `core/moderation/reports-api.service.ts` con `create({ targetType, targetId, category, explanation })` sobre `POST /reports` y el tipo `ReportResponse`; verificar con `reports-api.service.spec.ts` (ruta, cuerpo con y sin explicación, desenvoltura del sobre y propagación de `ApiFailure` con su `code` y `details`)
- [x] 2.2 Crear `core/moderation/reporter-account.service.ts` con `state` (`loading`, `guest`, `unverified`, `verified` o `unavailable`) y `accountId` como señales: sin sesión es `guest`; con sesión consulta `GET /me` una sola vez, comparte la respuesta entre consumidores, exige `phoneVerified` y estado `ACTIVE` para `verified`, pasa a `unavailable` si `GET /me` falla y recalcula cuando cambia el token; verificar con `reporter-account.service.spec.ts` (cada estado, una sola petición con varios consumidores, cambio de sesión, error de `GET /me`)

## 3. Frontend: componente de reporte

- [ ] 3.1 Crear `shared/ui/report-action` (`.ts`, `.html` y `.css` externos) con la visibilidad: botón para `verified` que no es titular del objetivo, aviso «Verifica tu cuenta para reportar» para `unverified`, enlace a `/login` para `guest`, y nada para el titular y para `loading` y `unavailable`; verificar con el spec del componente (un caso por estado, el titular de la oferta y el de la cuenta reportada no ven la acción)
- [ ] 3.2 Agregar al componente el formulario inline: categorías de `REPORT_CATEGORIES_BY_TARGET` con rótulo y opción inicial «Elige una categoría», explicación con contador `n / 1000` y validación local de categoría y de «Otro» con texto («Indica de qué se trata»), envío con `finalize()`, campos y botón deshabilitados con «Enviando…», y los resultados: `201` cierra el formulario y muestra el mensaje de éxito, `409 REPORT_ALREADY_OPEN` aviso informativo, `details` de `category` y `explanation` bajo su campo, y `403`, `400 CANNOT_REPORT_OWN_ACCOUNT` y cualquier otro error junto al botón con el formulario disponible; verificar con el spec del componente (categorías de oferta y de cuenta, «Otro» sin explicación sin llamada al servidor, cuerpo enviado, cada error, y una prueba de error que deja el botón disponible)
- [ ] 3.3 Formatear con `npm run format` los `.html` y `.css` del componente; verificar con `npm run format:check`

## 4. Frontend: las tres pantallas

- [ ] 4.1 En `offer-detail-page` mostrar «Reportar oferta» (objetivo `OFFER` con el id) y «Reportar al autor» (objetivo `USER` con `authorId`), cada una con su formulario; verificar con el spec de la pantalla (los dos objetivos y sus ids en `POST /reports`, el autor no los ve, el visitante ve el enlace a iniciar sesión)
- [ ] 4.2 En `employer-applications-page` mostrar «Reportar» en cada postulación (objetivo `USER` con `applicantId`) con un formulario independiente por fila y una sola llamada a `GET /me`; verificar con el spec de la pantalla (el id de cada fila, abrir un formulario no afecta a otro, una sola petición a `/me` con varias filas)
- [ ] 4.3 En `my-applications-page` mostrar «Reportar oferta» en cada postulación (objetivo `OFFER` con `offerId`), también en las cerradas; verificar con el spec de la pantalla (el `offerId` enviado y el formulario por fila)
- [ ] 4.4 Formatear con `npm run format` los `.html` y `.css` tocados; verificar con `npm run format:check`

## 5. Verificación final

- [ ] 5.1 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida) y la del frontend (`ng test`, `ng build` y `npm run format:check`) sin pruebas omitidas, y comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`
- [ ] 5.2 Ejecutar `scripts/e2e-api.ps1` contra Compose reconstruido y verificar que pasa sin fallos
- [ ] 5.3 Recorrer en el navegador el reporte de una oferta y de su autor desde el detalle, de un postulante desde las postulaciones recibidas y de una oferta desde Mis postulaciones, con una cuenta verificada, una sin verificar, un visitante y la persona autora, y comprobar el reporte en `/admin/reports` (verificación manual con las cuentas de `docs/dev-test-users.md`)

## Workflow follow-up

- Al archivar, marcar `add-report-ui` (#11) como ✅ en `docs/orden-de-implementacion.md`, dejar `route-reported-offers-to-review` (#13) como siguiente y quitar la decisión pendiente sobre dónde reportar a un usuario de esa tabla y de `docs/TODO.md`.
- Anotar en `docs/TODO.md` que `authorId` queda visible en la oferta pública, para revisarlo junto con la fuga de `authorPhone` y `phone` en las respuestas administrativas.
- Avisar en `add-moderation-notices-ui` (#14) que el mensaje de éxito de un reporte promete un aviso cuando se resuelva: ese aviso (`REPORT`) debe poder verse allí.
