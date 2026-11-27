# Proposal

## Why

RF-028 exige registrar las acciones de moderación (ej. "Admin X - rechazó oferta X - fecha - Motivo: oferta falsa"). El backend las registra y las expone en `GET /api/admin/actions`, pero no hay pantalla para consultarlas. Además, el endpoint devuelve todo el historial sin paginar.

## What Changes

- Agregar la página `admin/history` con actor, acción, objetivo, motivo y fecha.
- Filtrar por tipo de objetivo, actor y rango de fechas.
- Paginar el endpoint `/api/admin/actions`.
- Mostrar nombres legibles (actor y objetivo) en lugar de solo IDs.
- Rotular en español las acciones que el historial ya registra y la pantalla no conoce: `COMPANY_VERIFICATION_REVOKED` (sobre la cuenta, de `add-company-verification-revocation`) e `INACTIVATED` (sobre cada oferta inactivada por esa revocación), junto con `CONTACT_OPENED` y las que se agreguen antes.
- Rotular también la acción `WARN` (advertencia a una cuenta, de `add-user-warnings`) y agregar un índice del historial por tipo y objetivo `(target_type, target_id)`: hoy el conteo de advertencias de cada cuenta recorre el historial sin índice y este change, que filtra por tipo de objetivo, es donde corresponde.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: consulta paginada y filtrable del historial.

## Impact

- Backend: `AdminModerationController.actions`, `ModerationActionRepository` (consulta paginada con filtros), `ModerationActionResponse`.
- Frontend: nueva página en `features/admin/pages`, `admin-api.service.ts`, `admin.routes.ts`.

## Configuración para producción

No requiere.

## Dudas abiertas

1. ¿El historial es visible para `MODERATOR` o solo para `ADMIN`? Hoy ambos acceden.
