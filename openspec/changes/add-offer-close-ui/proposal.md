# Proposal

## Why

RF-008 y el flujo principal ("se cierra la publicación si se reporta como completada") exigen que el autor cierre su oferta. El backend lo soporta (`POST /api/offers/{id}/close`, solo ofertas `ACTIVE`), pero no hay botón en el frontend.

## What Changes

- Agregar la acción "Cerrar oferta (vacante cubierta)" en "mis ofertas" para ofertas activas, con confirmación integrada en la página.
- Mostrar el estado `CLOSED` como "Vacante cerrada".
- Definir qué pasa con las postulaciones abiertas al cerrar (ver dudas).

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: escenarios de interfaz para el cierre.
- `job-applications`: posible efecto del cierre sobre las postulaciones abiertas.

## Impact

- Frontend: `offers-api.service.ts` (`close`), `publish-offer-page` (sección mis ofertas).
- Backend: según la duda 1.

## Configuración para producción

No requiere.

## Dudas abiertas

1. Al cerrar, ¿las postulaciones `SUBMITTED`/`IN_REVIEW` deben pasar a otro estado y avisar al postulante?
2. ¿Puede cerrarse una oferta `INACTIVE`? Hoy solo `ACTIVE`.
