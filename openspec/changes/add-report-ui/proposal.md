# Proposal

## Why

RF-024 y RF-025 piden que los usuarios reporten publicaciones y usuarios. El backend ya lo soporta (`POST /api/reports`), pero no existe ningún botón ni formulario en el frontend, así que nadie puede reportar.

## What Changes

- Agregar la acción "Reportar oferta" en el detalle de la oferta, visible para usuarios autenticados y verificados que no sean el autor.
- Agregar la acción "Reportar usuario" donde se muestre otro usuario (autor de la oferta, postulante en la vista de la empresa).
- Formulario en un diálogo: categoría (según el tipo de objetivo) y explicación (obligatoria en "Otro").
- Manejar los errores conocidos del backend: reporte duplicado (409), autorreporte (400) y cuenta no verificada (403).

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: escenarios de interfaz para enviar reportes.

## Impact

- Frontend: nuevo `reports-api.service.ts` en `core`, componente de diálogo compartido, `offer-detail-page`, `employer-applications-page`.
- Backend: ninguno. Si se implementa `split-report-categories`, conviene hacerlo antes.

## Configuración para producción

No requiere.

## Dudas abiertas

1. ¿Dónde se puede reportar a un usuario si los perfiles no son públicos? Propuesta: desde la oferta (al autor) y desde la postulación (al postulante).
