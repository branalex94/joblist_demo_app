# Proposal

## Why

La sección 8E incluye ocultar, restaurar y cerrar publicaciones. El backend lo soporta (`PATCH /api/admin/offers/{id}/moderation` con `HIDE`, `RESTORE` y `CLOSE`), pero `admin-offers-page` solo lista las pendientes y permite aprobar o rechazar.

## What Changes

- Ampliar el listado administrativo de ofertas a todas las ofertas, con filtro por estado (no solo `PENDING_REVIEW`).
- Agregar las acciones ocultar, restaurar y cerrar, con motivo obligatorio y según el estado de la oferta.
- Agregar un endpoint administrativo de listado de ofertas por estado (hoy solo existe `/pending`).

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: listado administrativo completo de ofertas y escenarios de interfaz.

## Impact

- Backend: `AdminOfferReviewController` (listado paginado por estado), `OfferService`.
- Frontend: `admin-offers-page`, `admin-api.service.ts`.

## Configuración para producción

No requiere.

## Dudas abiertas

Ninguna.
