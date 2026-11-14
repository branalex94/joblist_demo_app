# Proposal

## Why

El backend ya permite recuperar la contraseña (`POST /api/auth/recovery` con el teléfono y `POST /api/auth/recovery/confirm` con teléfono, código de 6 dígitos y nueva contraseña de 12 a 72 caracteres; al confirmar se revocan todas las sesiones). No hay pantallas para hacerlo, así que un usuario que olvida su contraseña no tiene salida. También es la vía con la que el primer administrador fija su contraseña: `bootstrap-platform-admin` crea la cuenta con una clave inutilizable, y el administrador pide un código desde "¿Olvidaste tu contraseña?" y define la suya. Es además la recuperación normal de un administrador antes de recurrir al procedimiento de emergencia. Por eso entra en el MVP.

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
- Los códigos se entregan por el canal que esté configurado (`APP_VERIFICATION_SENDER`, ver el change archivado `add-placeholder-verification-sender`). En el piloto cerrado es el canal provisional por log: un operador lee `VERIFICATION_CODE` en los logs y se lo entrega a la persona (procedimiento en `docs/deploy-render.md`). Con `add-sms-verification-provider` los códigos llegan automáticamente, sin cambios en esta pantalla.
- Es requisito para el primer ingreso de un administrador creado con `bootstrap-platform-admin`.

## Configuración para producción

No requiere. Usa la configuración del canal de entrega de códigos ya definida.

## Pendientes

Ninguno.
