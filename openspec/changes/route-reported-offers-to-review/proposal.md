# Proposal

## Why

La sección 6 dice que 10 reportes de usuarios únicos envían la publicación a revisión. El código marca `flaggedForReview` en la oferta, pero **ningún código lee ese campo**: la oferta sigue `ACTIVE` y no aparece en `/admin/offers/pending`.

## Decisiones confirmadas

- Al alcanzar el umbral, la oferta **se oculta** del público hasta que un moderador la revise.
- El umbral es **configurable**. El documento dice 10, pero con pocos usuarios se espera bajarlo a ~3.

## What Changes

- Al alcanzar el umbral de reportantes únicos, pasar la oferta a `PENDING_REVIEW` (deja de ser visible públicamente) y marcarla como "por reportes".
- Mostrar en la cola de revisión las ofertas marcadas, con el conteo y las categorías de los reportes.
- Al aprobar: restaurar la oferta a `ACTIVE`, limpiar la marca y descartar los reportes asociados. Al rechazar u ocultar: resolver los reportes como válidos (alimenta las sanciones de `add-automatic-temporary-suspension`).
- Avisar al autor que su oferta está en revisión y por qué (8H).

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: efecto del umbral de reportes sobre la oferta.
- `job-offers`: transición a revisión por reportes.

## Impact

- Backend: `ReportService.submit`, `JobOffer.flagForReview`, `OfferService.pendingReview`, `ModerationService`.
- Frontend: `admin-offers-page` (indicador "reportada").

## Configuración para producción

| Variable | Valor inicial | Uso |
|---|---|---|
| `APP_MODERATION_OFFER_REPORT_THRESHOLD` | `3` | Reportantes únicos para ocultar y enviar a revisión (el documento dice 10) |

## Pendientes

- Ver `docs/TODO.md`: valor inicial definitivo (3 o 10) y si se debe actualizar el documento de producto.
