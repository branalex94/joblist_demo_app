# Proposal

## Why

Las apelaciones (8G) llegan al backend y existen `GET /api/admin/appeals/queue` y `PATCH /api/admin/appeals/{id}/resolution`, pero no hay pantalla administrativa para resolverlas.

## What Changes

- Agregar la página `admin/appeals` con la cola de apelaciones abiertas: apelante, objetivo (cuenta u oferta), explicación y fecha.
- Mostrar el contexto: motivo original de la suspensión o el rechazo.
- Aceptar o rechazar con motivo obligatorio.
- La decisión se toma en el diálogo de acción (`ActionDialogService`, `add-action-dialogs` #40, archivado), con el motivo obligatorio, y su resultado se informa con un toast.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: escenarios de interfaz para resolver apelaciones.

## Impact

- Frontend: `admin-api.service.ts`, nueva página en `features/admin/pages`, `admin.routes.ts`.
- Backend: posiblemente ampliar `ModerationAppealResponse` con el motivo original.

## Configuración para producción

No requiere (si se aprueban adjuntos en `add-appeal-ui`, se visualizarían desde el almacenamiento definido allí).

## Dudas abiertas

Ninguna propia; depende de las decisiones de `add-appeal-ui`.
