# Proposal

## Why

Entre las acciones del moderador (sección 8E) está "advertir a usuarios", pero hoy solo existen suspender y restaurar cuentas. Además, la escalera de sanciones confirmada en `add-automatic-temporary-suspension` usa la advertencia como primer nivel.

## What Changes

- Agregar la acción de moderación `WARN` sobre una cuenta, con motivo obligatorio. Puede aplicarla un moderador o el sistema (primer nivel de la escalera).
- Registrar la advertencia en el historial de moderación y avisar al usuario (reutilizando `ModerationNotice`).
- Mostrar el número de advertencias y el nivel de sanción en el listado administrativo de usuarios.
- Agregar el botón "Advertir" en `admin-users-page`.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: nueva acción de advertencia a usuarios.

## Impact

- Backend: `ModerationService`, `AdminModerationController`, `AccountManagementResponse`.
- Frontend: `admin-users-page`, `admin-api.service.ts`.
- Debe implementarse antes de `add-automatic-temporary-suspension`.

## Configuración para producción

No requiere.

## Pendientes

- Ver `docs/TODO.md`: si una advertencia manual cuenta como un escalón de la escalera, y si el usuario debe confirmar que la leyó.
