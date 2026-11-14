# Proposal

## Why

El backend ya permite recuperar la contraseña (`POST /api/auth/recovery` con el teléfono y `POST /api/auth/recovery/confirm` con teléfono, código de 6 dígitos y nueva contraseña de 12 a 72 caracteres; al confirmar se revocan todas las sesiones). No hay pantallas para hacerlo, así que un usuario que olvida su contraseña no tiene salida. También es la vía normal de recuperación de un administrador antes de recurrir al procedimiento de emergencia de `bootstrap-platform-admin`.

## What Changes

- Agregar el enlace "¿Olvidaste tu contraseña?" en `login-page`.
- Agregar la página de solicitud: teléfono y mensaje genérico ("si el número está registrado, recibirás un código"), sin revelar si la cuenta existe; el backend ya responde igual en ambos casos.
- Agregar la página de confirmación: código, nueva contraseña y confirmación, con validaciones iguales a las del backend, reenvío con cuenta regresiva de 60 s y manejo de código inválido o vencido.
- Al terminar, redirigir al login con un mensaje de éxito.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: escenarios de interfaz para la recuperación de contraseña.

## Impact

- Frontend: `auth-api.service.ts` (métodos de recuperación), dos páginas nuevas en `features/auth/pages`, `auth.routes.ts` (con `guestGuard`), enlace en `login-page`.
- Backend: ninguno.
- Depende de `add-sms-verification-provider` para funcionar en producción.

## Configuración para producción

No requiere (depende de la del proveedor de SMS).

## Pendientes

Ninguno.
