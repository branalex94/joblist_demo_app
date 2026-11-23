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

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: categorías de reporte según el tipo de objetivo, explicación obligatoria en «Otro», migración de los reportes existentes y rótulos en el panel.

## Impact

- **Backend:** `ReportCategory` (cada valor declara a qué objetivos aplica), `ReportService.submit` (valida categoría y explicación), dos `ErrorCode` nuevos, migración `V9`, pruebas.
- **Frontend:** `core/admin/admin-api.service.ts` (tipo de la categoría), nuevo `core/moderation/report-labels.ts`, `admin-reports-page` y sus specs.
- **Datos:** migración `V9` (la siguiente libre; `V1` a `V8` están usadas). Los valores se guardan como texto con un `CHECK`, así que la migración reemplaza la restricción y convierte los datos en la misma versión.
- **Contrato de la API:** modifica `POST /api/reports` (nuevos `400` y valores de `category`). `GET /api/admin/reports` conserva su forma; solo cambian los valores de `category`. Ninguna colección cambia su página ni su orden. Sin cambios en `api-contract`.
- **Documentación y scripts:** `docs/api.md` (catálogo de errores y categorías de `POST /reports`), `scripts/e2e-api.ps1` (casos nuevos de categoría) y `docs/orden-de-implementacion.md` al archivar.
- **Estándares:** cumple el contrato de la API, `docs/frontend_conventions.md` y la guía de `docs/database-migrations.md`. No define ni modifica estándares.
- **Otros changes:** `add-report-ui` (#11) usa estas categorías y los rótulos. `localize-domain-labels` (#30) incluye los reportes en su alcance: si llega después, debe mover `report-labels.ts` a `core/i18n/labels.ts` en lugar de duplicarlo.

## Configuración para producción

- La migración `V9` se aplica sola al arrancar el backend (Flyway); no hay scripts SQL manuales. Conviene un respaldo de `moderation_reports` antes de desplegar, porque la conversión no es reversible sin él.
- Backend y frontend se despliegan juntos: el frontend anterior no conoce las categorías nuevas.
