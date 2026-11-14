# Proposal

## Why

RF-003 exige iniciar y cerrar sesión de forma segura. `SessionService.logout()` y `POST /api/auth/logout` existen, pero ningún componente los usa: no hay botón para cerrar sesión.

## What Changes

- Agregar "Cerrar sesión" en la navegación para usuarios autenticados.
- Al cerrar: revocar el refresh token en el backend, limpiar la sesión local y redirigir al inicio, aunque la llamada al backend falle.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: escenario de interfaz para cerrar sesión.

## Impact

- Frontend: layout o navegación (coordinar con `add-public-and-user-dashboards`), `session.service.ts`.
- Backend: ninguno.

## Configuración para producción

No requiere.

## Dudas abiertas

Ninguna. Si no existe aún el layout global, el botón puede ir temporalmente en `account-page`.
