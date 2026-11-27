# Proposal

## Why

La sección 8E distingue suspensión temporal y permanente. El backend acepta `suspendedUntil`, pero `admin-users-page` siempre envía `suspendedUntil: null`, así que toda suspensión desde la UI es permanente.

## What Changes

- En el diálogo de suspensión, elegir entre temporal (con duración o fecha de fin) y permanente.
- Mostrar en el listado de usuarios el tipo de suspensión y la fecha de fin.
- Validar en el backend que la fecha de fin sea futura.
- El diálogo de suspensión usa `ActionDialogService` (`add-action-dialogs`, #40, archivado): la duración o la fecha de fin son campos propios del diálogo (`body` y `canConfirm`) junto al motivo, y el resultado se informa con un toast.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: escenarios de interfaz para la suspensión temporal.

## Impact

- Frontend: `admin-users-page`, `admin-api.service.ts` (`suspendAccount` recibe la fecha).
- Backend: validación en `ModerationService.suspendAccount`; `AccountManagementResponse` incluye `suspendedUntil`.

## Configuración para producción

No requiere.

## Dudas abiertas

1. ¿Duraciones predefinidas (1, 7, 30 días) o fecha libre? Recomendación: predefinidas.
