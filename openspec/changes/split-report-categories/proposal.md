# Proposal

## Why

La sección 8D define listas distintas de categorías de reporte:
- publicaciones: oferta sospechosa, información falsa, contenido inapropiado, posible estafa, spam, otro
- usuarios: suplantación, acoso, comportamiento sospechoso, intento de estafa, otro

El código usa una sola lista: `FRAUD, SPAM, MISLEADING, ABUSIVE, ILLEGAL, PRIVACY, OTHER`.

## What Changes

- Definir dos listas de categorías alineadas con el documento y validar que la categoría corresponda al tipo de objetivo (`OFFER`/`USER`).
- Exigir explicación cuando la categoría sea "Otro (indicar)".
- Migrar los reportes existentes a las nuevas categorías.
- Mostrar etiquetas en español en el panel de reportes.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: categorías de reporte según el tipo de objetivo.

## Impact

- Backend: `ReportCategory`, `CreateReportRequest`, validación en `ReportService`.
- Frontend: `admin-reports-page` y el formulario de `add-report-ui`.
- **Datos:** las categorías se guardan como texto (`EnumType.STRING`). No hay Flyway ni Liquibase, y `ddl-auto=update` no migra valores, así que se requiere un script SQL.

## Configuración para producción

- Ejecutar el script de migración de categorías antes del despliegue.

## Dudas abiertas

1. ¿Se conservan `ILLEGAL` y `PRIVACY` (cubren contenido prohibido de la sección 8C) como categorías adicionales, o se sigue el documento al pie de la letra?
2. ¿Conviene adoptar Flyway ahora, ya que esta es la primera migración de datos?
