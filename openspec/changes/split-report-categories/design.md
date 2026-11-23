# Design

## Context

- `ReportCategory` es un único enum (`FRAUD, SPAM, MISLEADING, ABUSIVE, ILLEGAL, PRIVACY, OTHER`) guardado como texto en `moderation_reports.category` (`varchar(24)`, `NOT NULL`) con el `CHECK` `moderation_reports_category_check`, que viene de `V1__baseline.sql`. `V1` a `V8` ya están usadas.
- `ReportService.submit` valida la cuenta del reportante y luego el objetivo (`validateTarget`: usuario inexistente 404, autorreporte 400, oferta inexistente 404). No mira la categoría ni la explicación (solo `@Size(max = 1000)`).
- `ModerationReport`, `ReportResponse` y `ReportManagementResponse` exponen la categoría como el enum. La clave de deduplicación no incluye la categoría.
- El frontend solo muestra la categoría en `admin-reports-page` (`{{ report.targetType }} #id · {{ report.category }}`); el formulario de reporte no existe todavía (`add-report-ui`).
- Motivación y alcance: ver `proposal.md`. Requisitos: ver `specs/moderation/spec.md`.

## Goals / Non-Goals

**Goals:**
- Que sea imposible registrar un reporte con una categoría que no corresponde a su objetivo, y que el error diga al frontend qué campo corregir.
- Migrar los datos sin perder ningún reporte ni cambiar su estado, resolución ni clave de deduplicación.
- Dejar una única fuente en el frontend de las categorías por objetivo y sus rótulos, reutilizable por `add-report-ui`.

**Non-Goals:**
- Un endpoint que sirva el catálogo de categorías (ver Decisión 4).
- Categorías administrables desde la interfaz.
- Cambiar umbrales, deduplicación, reglas de reincidencia o el flujo de resolución.
- El formulario de reporte (`add-report-ui`) y la traducción del resto de valores del panel (`localize-domain-labels`).

## Decisions

**1. Un solo enum con el objetivo al que aplica cada valor.**
`ReportCategory` conserva un único tipo y cada constante declara los `ReportTargetType` donde es válida (`appliesTo(ReportTargetType)`). `PRIVACY` y `OTHER` aplican a ambos; `ILLEGAL` y las categorías de oferta, solo a `OFFER`; las de usuario, solo a `USER`.
- *Alternativa: dos enums y dos columnas.* Duplica el modelo, la entidad y los DTO y obliga a una columna nula según el objetivo.
- *Alternativa: dos enums sobre la misma columna.* Hibernate no mapea una columna a dos tipos.
- El enum único deja la entidad, los DTO y la columna como están.

**2. Valores en inglés, rótulos en español en el frontend.** Los valores nuevos siguen la convención de identificadores estables del contrato (`MAYÚSCULAS_CON_GUION_BAJO`). El texto en español vive solo en `core/moderation/report-labels.ts`; el frontend no depende de ningún `msg`.

**3. Dos `ErrorCode` nuevos, con `details` por campo.** `REPORT_CATEGORY_NOT_ALLOWED` y `REPORT_EXPLANATION_REQUIRED`, ambos 400, siguiendo el precedente de `REJECTION_REASON_REQUIRED` y `REASON_REQUIRED`. Cada uno se lanza como `ApiException` con `details = [{ field, code, msg }]` (`category` o `explanation`) para que el formulario muestre el error bajo el campo (`docs/frontend_conventions.md`, punto 13) sin adivinar por el `msg`.
- *Alternativa: `VALIDATION_FAILED` genérico.* El `details[].code` serviría, pero el frontend perdería un `code` de primer nivel con el que decidir.
- Una categoría que no existe en el enum (`FRAUD`, texto libre) ya la rechaza la deserialización como `400 MALFORMED_REQUEST` (el mismo código que cualquier valor desconocido de un campo cerrado); no se agrega código para eso.

**4. Catálogo de categorías declarado en el frontend, sin endpoint.** Son pocas, estables y cambian junto con el backend (se despliegan juntos). Un endpoint agregaría un contrato, una llamada más por formulario y un estado de carga. Si luego se vuelven administrables, se revisa.

**5. Orden de validación: categoría y explicación antes del objetivo.** `submit` valida primero la cuenta (403), después la categoría y la explicación (400) y luego el objetivo (404 o 400) y el duplicado (409). El error de entrada sale aunque el objetivo no exista y no se consulta la base para una solicitud inválida. La explicación se normaliza como hoy (`normalize`: vacío o en blanco pasa a `null`) y la regla se evalúa sobre el valor normalizado.

**6. Una sola migración `V9` con la restricción y los datos.** `DROP CONSTRAINT`, un `UPDATE` por tipo de objetivo y `ADD CONSTRAINT` forman una unidad: si la conversión falla, el `CHECK` viejo no puede quedar suelto. Es la secuencia que documenta `docs/database-migrations.md`; Flyway corre cada migración en una transacción, así que un fallo la revierte entera.

Mapa de datos (por `target_type`):

```
categoría vieja   OFFER                      USER
FRAUD             SCAM                       SCAM_ATTEMPT
SPAM              SPAM                       SUSPICIOUS_BEHAVIOR
MISLEADING        FALSE_INFORMATION          SUSPICIOUS_BEHAVIOR
ABUSIVE           INAPPROPRIATE_CONTENT      HARASSMENT
ILLEGAL           ILLEGAL                    OTHER
PRIVACY           PRIVACY                    PRIVACY
OTHER             OTHER                      OTHER
```

Los reportes de usuario con `ILLEGAL` pasan a `OTHER` conservando su explicación. Los `OTHER` sin explicación se mantienen así: la regla nueva rige solo al crear.

**7. Módulo de rótulos en el frontend.** `core/moderation/report-labels.ts` exporta el tipo `ReportCategory` (unión), `REPORT_CATEGORIES_BY_TARGET`, `reportCategoryLabel(category)` y `reportTargetLabel(type)`. `AdminReport.category` pasa de `string` a ese tipo. Su nombre anticipa el reuso por `add-report-ui`; si `localize-domain-labels` llega después, lo mueve a `core/i18n/labels.ts`.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API (`api-contract`) | `POST /reports` devuelve `ApiResponse<ReportResponse>` con `201`; los dos errores nuevos usan el sobre con `data` nulo y `details`. No hay colecciones nuevas |
| Errores con `ErrorCode` | Dos constantes nuevas con su estado, documentadas en `docs/api.md` (`ErrorCatalogDocTest`) |
| Migraciones Flyway (`docs/database-migrations.md`) | `V9` sin editar migraciones aplicadas, `CHECK` reemplazado y datos convertidos en la misma versión; se verifica con `SchemaMigrationTest` y una prueba con datos reales |
| Estados de carga y formularios (`frontend_conventions.md`, 12 y 13) | No hay formularios ni llamadas nuevas. Como toca `admin-reports-page`, corrige sus indicadores que hoy se apagan solo en `complete` (`finalize()`), con prueba de error |
| Formato de HTML y CSS | Prettier sobre los archivos tocados (`npm run format`) |
| Una prueba por archivo de lógica | `ReportCategory`, `ReportService` y `report-labels.ts` tienen la suya |

**Endpoints modificados**
- `POST /api/reports`: `ApiResponse<ReportResponse>`, `201`. Errores: `401 UNAUTHENTICATED`, `403 VERIFIED_ACCOUNT_REQUIRED`, `400 VALIDATION_FAILED` (cuerpo incompleto), `400 MALFORMED_REQUEST` (categoría o tipo desconocido), `400 REPORT_CATEGORY_NOT_ALLOWED` (nuevo), `400 REPORT_EXPLANATION_REQUIRED` (nuevo), `400 CANNOT_REPORT_OWN_ACCOUNT`, `404 REPORTED_USER_NOT_FOUND`, `404 REPORTED_OFFER_NOT_FOUND`, `409 REPORT_ALREADY_OPEN`. No es una colección ni tiene consulta con parámetros opcionales.
- `GET /api/admin/reports`: solo cambian los valores de `category`. Conserva `ApiResponse<Page>`, el orden `createdAt` ascendente con `id` de desempate y la misma lista blanca de `sort`.

## Risks / Trade-offs

- **[La conversión mezcla significados]** (un `MISLEADING` o un `SPAM` de usuario pasa a `SUSPICIOUS_BEHAVIOR`) → el mapa conserva la intención más cercana y la explicación original se mantiene. Se acepta la pérdida de matiz: son pocos reportes de un piloto cerrado.
- **[La migración no se revierte sin respaldo]** → respaldo de `moderation_reports` antes del despliegue y prueba con una fila de cada categoría y objetivo.
- **[Frontend y backend desalineados al desplegar]** → se despliegan juntos.
- **[El frontend conserva una categoría que el backend retiró]** → la prueba de `report-labels.ts` compara sus listas con el catálogo del spec.
- **[Pruebas existentes que enviaban `SPAM` a un usuario]** (`ModerationContractTest` espera `CANNOT_REPORT_OWN_ACCOUNT` y ahora recibiría `REPORT_CATEGORY_NOT_ALLOWED`) → se actualizan en la sección 1 de las tareas.
- **[Superposición con `localize-domain-labels`]** → ver Decisión 7; se avisa al archivar.

## Migration Plan

1. Respaldar `moderation_reports`.
2. Desplegar backend y frontend juntos; Flyway aplica `V9` al arrancar.
3. Comprobar con `select category, target_type, count(*) from moderation_reports group by 1, 2` que solo hay categorías nuevas y que el total no cambió.
4. Rollback: restaurar el respaldo y el despliegue anterior (una migración aplicada no se edita ni se revierte desde el código).
