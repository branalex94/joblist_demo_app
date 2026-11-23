# Tasks

## 1. Backend: categorías, validación y errores

- [x] 1.1 Reemplazar los valores de `ReportCategory` por los de las dos listas y agregar `appliesTo(ReportTargetType)`; verificar con `ReportCategoryTest` (cada valor aplica solo a los objetivos del spec: `PRIVACY` y `OTHER` a ambos, `ILLEGAL` solo a `OFFER`)
- [x] 1.2 Agregar `REPORT_CATEGORY_NOT_ALLOWED` y `REPORT_EXPLANATION_REQUIRED` (ambos 400) a `ErrorCode` y su fila en el catálogo de `docs/api.md`; verificar con `ErrorCatalogDocTest`
- [x] 1.3 En `ReportService.submit`, validar categoría y explicación tras la cuenta y antes del objetivo, con `details` en `category` y `explanation`; verificar con `ReportServiceTest` (categoría de otro objetivo; `OTHER` sin explicación y en blanco; `OTHER` con explicación recortada; otra categoría sin explicación; categoría inválida con objetivo inexistente da 400 y no 404)
- [x] 1.4 Actualizar las pruebas existentes a las categorías nuevas (`ReportServiceTest` con `SCAM` e `IMPERSONATION`; `ModerationContractTest` y `ErrorEndpointsContractTest` con una categoría válida para cada objetivo, de modo que el autorreporte siga dando `400 CANNOT_REPORT_OWN_ACCOUNT`); verificar con `mvnw.cmd test -Dtest=ReportServiceTest,ModerationContractTest,ErrorEndpointsContractTest`
- [x] 1.5 Agregar a `ModerationContractTest` los casos de contrato de `POST /reports`: `201` con el sobre completo; `400 REPORT_CATEGORY_NOT_ALLOWED` y `400 REPORT_EXPLANATION_REQUIRED` con `details`; `400 MALFORMED_REQUEST` con `FRAUD`; sin `status`, `statusCode` ni `error`; verificar con `mvnw.cmd test -Dtest=ModerationContractTest`
- [x] 1.6 Documentar en `docs/api.md` las categorías de `POST /reports` por objetivo y la regla de «Otro»; verificar que el texto coincide con `specs/moderation/spec.md`

## 2. Migración V9

- [x] 2.1 Crear `V9__split_report_categories.sql`: reemplazar `moderation_reports_category_check`, convertir los datos con el mapa del diseño según `target_type` y agregar el `CHECK` nuevo; verificar con `mvnw.cmd test -Dtest=SchemaMigrationTest` (requiere Docker)
- [x] 2.2 Agregar una prueba de migración con PostgreSQL real (Testcontainers) que inserte un reporte de cada categoría vieja para cada objetivo, aplique `V9` y compruebe la categoría nueva, el total, los estados y las claves de deduplicación sin cambios; verificar que pasa
- [x] 2.3 Actualizar en `docs/orden-de-implementacion.md` las migraciones usadas (`V9`) y revisar el ejemplo de `docs/database-migrations.md`; verificar leyendo ambos documentos

## 3. Frontend: tipo, rótulos y panel

- [x] 3.1 Crear `core/moderation/report-labels.ts` con el tipo `ReportCategory`, `REPORT_CATEGORIES_BY_TARGET`, `reportCategoryLabel` y `reportTargetLabel`; verificar con `report-labels.spec.ts` (cada categoría de cada objetivo tiene rótulo no vacío y las listas coinciden con el spec)
- [x] 3.2 Tipar `AdminReport.category` con `ReportCategory` en `admin-api.service.ts` y actualizar su spec; verificar con `ng test`
- [x] 3.3 En `admin-reports-page` mostrar «Oferta #id · Información falsa» con los rótulos y apagar `loading` y `resolvingReportId` con `finalize()`; verificar con el spec del componente (rótulos de oferta y de usuario, y una prueba de error que deja las acciones disponibles)
- [x] 3.4 Formatear con `npm run format` los `.html` y `.css` tocados; verificar con `npm run format:check`

## 4. Script E2E y verificación

- [x] 4.1 En `scripts/e2e-api.ps1` agregar `POST /reports` con categoría de otro objetivo (400) y `OTHER` sin explicación (400), conservando el reporte válido existente; verificar ejecutando el script contra Compose
- [x] 4.2 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida) y la del frontend (`ng test` y `ng build`) sin pruebas omitidas, y comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`
- [ ] 4.3 Recorrer en el navegador `/admin/reports` con un reporte de oferta y uno de usuario y confirmar los rótulos en español (verificación manual con las cuentas de `docs/dev-test-users.md`)

## 5. Backend: resumen del objetivo y contacto auditado

- [x] 5.1 Agregar `target { title, offerStatus, accountId, accountName, accountStatus }` a `ReportManagementResponse`, armado por lote sobre los ids de la página (ofertas y cuentas con `findAllById`, sin una consulta por reporte) y sin teléfono ni reportante; verificar con una prueba de integración contra PostgreSQL real sobre `GET /admin/reports` con una página mixta de reportes de oferta y de cuenta (campos de `target`, ausencia de `phone` y del reportante, mismo orden y misma lista blanca de `sort`)
- [x] 5.2 Agregar a `WhatsAppLinkBuilder` un método que recibe el texto del mensaje (el actual solo conoce el título de una oferta); verificar con `WhatsAppLinkBuilderTest` (número internacional, nacional de 10 dígitos y texto codificado)
- [x] 5.3 Crear `GET /admin/reports/{id}/contact` con `ReportContactResponse { accountId, accountName, phone, whatsappUrl }`, que registra un `ModerationAction` `CONTACT_OPENED` sobre la cuenta contactada con el reporte (y la oferta) en el motivo, sin generar aviso; verificar con `ModerationServiceTest` y `ModerationContractTest` (`200` con el sobre completo para oferta y para cuenta, dos aperturas dan dos registros en `GET /admin/actions`, `404 REPORT_NOT_FOUND`, `404 REPORTED_OFFER_NOT_FOUND`, `404 REPORTED_USER_NOT_FOUND` sin registro, `401` y `403 ACCESS_DENIED`, y ningún aviso a la cuenta contactada)
- [x] 5.4 Documentar en `docs/api.md` el `target` de los reportes y `GET /admin/reports/{id}/contact` (respuesta, errores y que queda registrado); verificar que el texto coincide con `specs/moderation/spec.md`

## 6. Backend: resolver con acción sobre el objetivo

- [x] 6.1 Agregar `ReportAction` (`HIDE`, `CLOSE`, `REJECT`, `SUSPEND`), los campos `action` y `suspendedUntil` a `ModerationDecisionRequest` y el `ErrorCode` `REPORT_ACTION_NOT_ALLOWED` (400) con su fila en `docs/api.md`; verificar con `ErrorCatalogDocTest` y una prueba de la validación de combinaciones (acción con `DISMISS`, `SUSPEND` sobre oferta, acción de oferta sobre cuenta, `suspendedUntil` sin `SUSPEND`)
- [x] 6.2 Componer en `ModerationService.resolveReport` la acción (`moderateOffer` o `suspendAccount`) con la resolución del reporte en una sola transacción, con un solo motivo; verificar con `ModerationServiceTest` (oculta, cierra, rechaza y suspende temporal y permanente; sin acción se comporta como antes; si la acción falla el reporte sigue `OPEN` y no se registra ni avisa nada)
- [x] 6.3 Agregar a `ModerationContractTest` los casos de `PATCH /admin/reports/{id}/resolution` con acción contra PostgreSQL real: `200` con el reporte `RESOLVED` y la oferta `HIDDEN` o `CLOSED` (con sus postulaciones abiertas cerradas), cuenta suspendida y sesiones revocadas, `400 REPORT_ACTION_NOT_ALLOWED`, `400 MALFORMED_REQUEST` con una acción desconocida, `409 OFFER_STATE_INVALID` y `403 ADMIN_SUSPENSION_FORBIDDEN` con el reporte aún `OPEN`, y otro reporte de la misma oferta que sigue `OPEN` con su resumen actualizado; verificar con `mvnw.cmd test -Dtest=ModerationContractTest`
- [x] 6.4 Documentar en `docs/api.md` el campo `action`, sus combinaciones, sus errores y que es todo o nada; verificar que el texto coincide con `specs/moderation/spec.md`

## 7. Frontend: panel de reportes con contexto y acciones

- [x] 7.1 Agregar a `core/admin/admin-api.service.ts` el `target` de `AdminReport`, `reportContact(id)` y la resolución con `action` y `suspendedUntil`, y sus tipos; verificar con `admin-api.service.spec.ts` (rutas, cuerpos y desenvoltura del sobre)
- [x] 7.2 En `admin-reports-page` mostrar el resumen del objetivo, el enlace «Ver oferta» a `/admin/offers?offerId=&status=` (no para `WITHDRAWN`) y el botón de contacto que muestra el teléfono, abre WhatsApp y avisa que el acceso queda registrado, con su error junto al botón y su indicador apagado con `finalize()`; verificar con el spec del componente (resumen de oferta y de cuenta, enlace, contacto con éxito y con error que deja el botón disponible)
- [x] 7.3 Agregar a cada fila la resolución con acción (solo las que admite el estado de la oferta; suspensión con fecha opcional para cuentas), con el aviso de que el motivo lo leerán el reportante y el afectado, y el error de la acción en la fila; verificar con el spec del componente (acciones por estado, envío del cuerpo, el reporte sale de la lista, `OFFER_STATE_INVALID` deja la fila con el error y el reporte en la lista)
- [x] 7.4 Formatear con `npm run format` los `.html` y `.css` tocados; verificar con `npm run format:check`

## 8. E2E y verificación final

- [x] 8.1 En `scripts/e2e-api.ps1` agregar el `target` de un reporte, la apertura de contacto con su acción `CONTACT_OPENED` en el historial y la resolución con `HIDE` que deja la oferta `HIDDEN`; verificar ejecutando el script contra Compose
- [x] 8.2 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida) y la del frontend (`ng test`, `ng build` y `npm run format:check`) sin pruebas omitidas, y comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`
- [ ] 8.3 Recorrer en el navegador `/admin/reports` con los reportes de prueba: resumen, «Ver oferta», contacto (y su registro en el historial), resolver con «Ocultar la oferta» y con «Suspender la cuenta» (verificación manual con las cuentas de `docs/dev-test-users.md`)

## 9. Frontend: datos de verificación en el panel de ofertas

- [x] 9.1 Agregar `salaryMin`, `salaryMax`, `address` y `contactEmail` a `AdminOffer` y un `salaryRangeLabel` (rango, «Desde», «Hasta» o nada) en `core/admin/offer-moderation.ts`; verificar con `offer-moderation.spec.ts` (rango completo, solo mínimo, solo máximo, sin salario)
- [x] 9.2 En `admin-offers-page` mostrar siempre salario, dirección, correo de contacto y fechas de publicación y de actualización (solo los que existen, sin el teléfono del autor) y abrir el detalle de la oferta enfocada por `offerId`; verificar con el spec del componente (datos visibles, datos ausentes, detalle abierto con `offerId` y cerrado sin él, ausencia del teléfono) y con `npm run format:check`
- [ ] 9.3 Recorrer en el navegador `/admin/offers?offerId=27&status=ACTIVE` y la lista sin `offerId` (verificación manual)

## Workflow follow-up

- Al archivar, anotar en `docs/TODO.md`, bajo este change, las dos mejoras de «Mejoras posteriores» del diseño: cerrar la fuga del teléfono en `GET /admin/offers` y `GET /admin/accounts`, y «resolver también los demás reportes del mismo objetivo».
- Avisar en `add-admin-moderation-history-ui` que el historial debe rotular la acción `CONTACT_OPENED`.
- Al archivar, marcar `split-report-categories` (#10) como ✅ en `docs/orden-de-implementacion.md`, dejar `add-report-ui` (#11) como siguiente y quitar la decisión pendiente sobre `ILLEGAL` y `PRIVACY` de esa tabla y de `docs/TODO.md`.
- Avisar en `localize-domain-labels` que `report-labels.ts` ya existe y debe moverse a `core/i18n/labels.ts`.
