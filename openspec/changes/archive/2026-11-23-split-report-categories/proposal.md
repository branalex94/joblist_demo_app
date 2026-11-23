# Proposal

## Why

La sección 8D define listas distintas de categorías de reporte:
- publicaciones: oferta sospechosa, información falsa, contenido inapropiado, posible estafa, spam, otro
- usuarios: suplantación, acoso, comportamiento sospechoso, intento de estafa, otro

El código usa una sola lista para ambos objetivos: `FRAUD, SPAM, MISLEADING, ABUSIVE, ILLEGAL, PRIVACY, OTHER`. Un reporte de usuario puede llevar «SPAM» y uno de oferta «ABUSIVE» sin que el sistema lo valide, y el panel de moderación muestra el identificador técnico. Hacerlo antes de `add-report-ui` evita construir el formulario de reporte sobre categorías que van a cambiar.

## What Changes

- Dos listas de categorías alineadas con el documento, más `ILLEGAL` (solo ofertas) y `PRIVACY` (ofertas y usuarios), que se conservan porque cubren el contenido prohibido de la sección 8C. Decidido con el equipo.
  - Ofertas: `SUSPICIOUS_OFFER`, `FALSE_INFORMATION`, `INAPPROPRIATE_CONTENT`, `SCAM`, `SPAM`, `ILLEGAL`, `PRIVACY`, `OTHER`.
  - Usuarios: `IMPERSONATION`, `HARASSMENT`, `SUSPICIOUS_BEHAVIOR`, `SCAM_ATTEMPT`, `PRIVACY`, `OTHER`.
- `POST /api/reports` valida que la categoría corresponda al tipo de objetivo (`OFFER` o `USER`) y rechaza con `400` y un `code` estable la que no corresponde. La validación ocurre antes de buscar el objetivo.
- La explicación es obligatoria cuando la categoría es `OTHER` («Otro (indicar)»).
- Migración Flyway `V9` que reasigna los reportes existentes a la categoría equivalente según su tipo de objetivo y reemplaza la restricción `moderation_reports_category_check`.
- Etiquetas en español para las categorías en el panel de reportes, en un módulo de rótulos que `add-report-ui` reutiliza para su formulario.

**Ampliación (contexto para resolver).** Al probar el panel se vio que una fila como «El salario publicado no coincide con lo que ofrecen» no deja verificar nada: no hay enlace a la oferta ni forma de contactar al autor, y resolver no actúa sobre el objetivo. Se amplía el change, con estas decisiones tomadas con el equipo:
- **Resumen del objetivo** en cada reporte: título y estado de la oferta, y nombre, estado e id de la cuenta contactable (el autor o la cuenta reportada). Sin teléfono y sin datos del reportante.
- **Contacto auditado:** `GET /admin/reports/{id}/contact` devuelve el teléfono y el enlace de WhatsApp de esa cuenta y registra en el historial de moderación quién contactó a quién, desde qué reporte y cuándo (`CONTACT_OPENED`). No se contacta al reportante: es criterio del equipo de moderación.
- **Resolver y actuar en un paso:** `PATCH /admin/reports/{id}/resolution` acepta una `action` opcional (`HIDE`, `CLOSE`, `REJECT` sobre una oferta; `SUSPEND` con fecha opcional sobre una cuenta) que se aplica con la resolución, con un solo motivo y todo o nada. Solo resuelve el reporte elegido; los demás reportes del mismo objetivo siguen abiertos.
- **Panel de ofertas:** la tarjeta muestra siempre salario, dirección, correo de contacto y fechas, y abre su detalle cuando se llega con `offerId`; no muestra el teléfono del autor. El modelo de la oferta no tiene un campo de requisitos: lo que el moderador lee son la descripción y las responsabilidades.
- **Panel de reportes:** muestra el resumen, un enlace «Ver oferta» al panel de moderación, el botón de contacto y la resolución con acción.
- **Anotaciones para más adelante** (en `docs/TODO.md` y en el diseño): cerrar la fuga del teléfono en `GET /admin/offers` y `GET /admin/accounts`, para que el registro de contactos sea completo, y ofrecer «resolver también los demás reportes del mismo objetivo».

El nombre `split-report-categories` queda corto para este alcance; se conserva porque el change ya está en curso.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: categorías de reporte según el tipo de objetivo, explicación obligatoria en «Otro», migración de los reportes existentes y rótulos en el panel; resumen del objetivo en cada reporte, contacto auditado, resolución con acción sobre el objetivo y panel de reportes con contexto.

## Impact

- **Backend:** `ReportCategory` (cada valor declara a qué objetivos aplica), `ReportService.submit` (valida categoría y explicación), dos `ErrorCode` nuevos, migración `V9`, pruebas. Ampliación: resumen del objetivo en `ReportManagementResponse`, nuevo `GET /admin/reports/{id}/contact`, `action` en `PATCH /admin/reports/{id}/resolution` (`ModerationService.resolveReport` compone `moderateOffer` y `suspendAccount` en su transacción), `ErrorCode` `REPORT_ACTION_NOT_ALLOWED`, y reutilización de `WhatsAppLinkBuilder` y de `moderation_actions` (sin tabla nueva ni migración).
- **Frontend:** `core/admin/admin-api.service.ts` (tipo de la categoría, resumen del objetivo, contacto y resolución con acción), nuevo `core/moderation/report-labels.ts`, `admin-reports-page` y sus specs.
- **Datos:** migración `V9` (la siguiente libre; `V1` a `V8` están usadas). Los valores se guardan como texto con un `CHECK`, así que la migración reemplaza la restricción y convierte los datos en la misma versión.
- **Contrato de la API:** modifica `POST /api/reports` (nuevos `400` y valores de `category`), `GET /api/admin/reports` (cada elemento gana `target`; la página, el orden y la lista blanca de `sort` no cambian), `PATCH /api/admin/reports/{id}/resolution` (`action` opcional y errores nuevos) y agrega `GET /api/admin/reports/{id}/contact`. Todos cumplen `ApiResponse<T>`. Sin cambios en `api-contract`.
- **Documentación y scripts:** `docs/api.md` (catálogo de errores, categorías, `target`, contacto y `action`), `scripts/e2e-api.ps1` (categoría, contacto y resolución con acción) y `docs/orden-de-implementacion.md` y `docs/TODO.md` al archivar.
- **Estándares:** cumple el contrato de la API, `docs/frontend_conventions.md` y la guía de `docs/database-migrations.md`. No define ni modifica estándares.
- **Otros changes:** `add-admin-moderation-history-ui` (#18) debe rotular la acción `CONTACT_OPENED` en el historial. `route-reported-offers-to-review` (#13) y `add-automatic-temporary-suspension` (#17) cuentan reportes válidos: un reporte resuelto con acción cuenta como `RESOLVED`, igual que hoy. `add-report-ui` (#11) usa estas categorías y los rótulos. `localize-domain-labels` (#30) incluye los reportes en su alcance: si llega después, debe mover `report-labels.ts` a `core/i18n/labels.ts` en lugar de duplicarlo.

## Configuración para producción

- La migración `V9` se aplica sola al arrancar el backend (Flyway); no hay scripts SQL manuales. Conviene un respaldo de `moderation_reports` antes de desplegar, porque la conversión no es reversible sin él.
- Backend y frontend se despliegan juntos: el frontend anterior no conoce las categorías nuevas.
