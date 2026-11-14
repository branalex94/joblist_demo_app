# Proposal

## Why

La sección 6 indica que una publicación requiere aprobación si el usuario es nuevo y no tiene más de 3 publicaciones. El código envía **todas** las ofertas nuevas a `PENDING_REVIEW`, lo que recarga a los moderadores y retrasa a publicadores confiables.

## Decisiones confirmadas

- Se sigue el documento: un usuario con **al menos 3 ofertas aprobadas** publica sin revisión previa.

## What Changes

- Al crear una oferta, publicarla directamente como `ACTIVE` si el autor cumple todo esto:
  - tiene al menos N ofertas aprobadas (N = 3 por defecto)
  - no tiene sanciones activas
  - ninguna otra regla la marca para revisión
- Mantener la revisión obligatoria hasta que el usuario alcance N aprobadas, incluida la primera publicación (sección 8D).
- Mantener la revisión de publicaciones editadas (8D, "publicaciones cambiadas") y de las detectadas por `add-sensitive-word-review`.
- Hacer configurable el umbral N.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: el estado inicial de una oferta depende del historial del autor.
- `moderation`: criterios de revisión obligatoria.

## Impact

- Backend: `OfferService.create`, `JobOffer` (constructor con estado inicial), consulta de ofertas aprobadas por autor.
- Una oferta cuenta como "aprobada" si alguna vez pasó a `ACTIVE` por decisión de moderación o publicación directa; conviene registrar `approvedAt` en la oferta para no depender del estado actual (una oferta cerrada sigue contando).

## Configuración para producción

| Variable | Valor inicial | Uso |
|---|---|---|
| `APP_MODERATION_TRUSTED_PUBLISHER_THRESHOLD` | `3` | Ofertas aprobadas necesarias para publicar sin revisión |

## Pendientes

- Ver `docs/TODO.md`: ¿un usuario que sale de una suspensión vuelve a requerir revisión?
