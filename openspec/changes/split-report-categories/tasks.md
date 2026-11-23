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

## Workflow follow-up

- Al archivar, marcar `split-report-categories` (#10) como ✅ en `docs/orden-de-implementacion.md`, dejar `add-report-ui` (#11) como siguiente y quitar la decisión pendiente sobre `ILLEGAL` y `PRIVACY` de esa tabla y de `docs/TODO.md`.
- Avisar en `localize-domain-labels` que `report-labels.ts` ya existe y debe moverse a `core/i18n/labels.ts`.
