# Proposal

## Why

El backend ya permite recuperar la contraseña (`POST /api/auth/recovery` con el teléfono y `POST /api/auth/recovery/confirm` con teléfono, código de 6 dígitos y nueva contraseña de 12 a 72 caracteres; al confirmar se revocan todas las sesiones). No hay pantallas para hacerlo, así que un usuario que olvida su contraseña no tiene salida. También es la vía con la que el primer administrador fija su contraseña: `bootstrap-platform-admin` crea la cuenta con una clave inutilizable, y el administrador pide un código desde "¿Olvidaste tu contraseña?" y define la suya. Es además la recuperación normal de un administrador antes de recurrir al procedimiento de emergencia. Por eso entra en el MVP.

## Decisiones confirmadas

- **Dos rutas** (`/recovery` y `/recovery/confirm`), no una página con dos pasos. En el piloto cerrado un operador lee el código en el log y se lo entrega a mano, a veces horas después; la persona debe poder volver a `/recovery/confirm` con el código en la mano. Por eso el teléfono es siempre un campo editable en la confirmación: se rellena con el valor del paso anterior cuando viene de él, y se escribe cuando entra directo. El teléfono viaja por estado de navegación, nunca por la URL.
- **Mensaje genérico**: el backend responde igual exista o no la cuenta, e incluso cuando traga el límite de envíos. La pantalla no promete que un código fue enviado ni distingue casos. La cuenta regresiva de reenvío (60 s) es solo del cliente.
- **Éxito de la recuperación**: redirige al login con un mensaje de éxito (por estado de navegación) que avisa que se cerraron las sesiones en todos los dispositivos.
- **Destino por defecto del login**: tras iniciar sesión sin `returnUrl`, la persona va a `/offers` (hoy va a `/account`). El landing definitivo lo entrega `add-public-and-user-dashboards`, que debe mover este destino a `/`. Aplica a todos los inicios de sesión, no solo a los posteriores a una recuperación.

## What Changes

- Agregar el enlace "¿Olvidaste tu contraseña?" en `login-page`.
- Agregar la página de solicitud (`/recovery`): teléfono, mensaje genérico, enlace "Ya tengo un código" y paso a la confirmación.
- Agregar la página de confirmación (`/recovery/confirm`): teléfono, código, nueva contraseña y su confirmación, con las mismas validaciones del backend, reenvío con cuenta regresiva de 60 s y manejo de código inválido o vencido (el backend no los distingue).
- Al confirmar, redirigir al login con un mensaje de éxito.
- `login-page`: mostrar ese mensaje y cambiar el destino por defecto a `/offers`.
- Documentar el procedimiento del primer ingreso del administrador con estas pantallas.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: el spec no describe hoy la recuperación de contraseña, ni siquiera la del backend. Se agrega el requisito de recuperación por código (comportamiento ya existente del backend, ahora normativo) y los requisitos de interfaz de la recuperación y del destino tras iniciar sesión.

## Estándares

Aplican: contrato de la API (`api-contract`) y `docs/frontend_conventions.md` (carpeta propia por pantalla con `.ts`, `.html` y hoja de estilos externos, estados de carga y error, `aria-busy` y `role="status"`, reutilizar componentes de `shared/ui`). Se sigue el patrón de `register-page` (formularios reactivos, `ApiFailure`, `app-button`, `app-error-state`, `app-loading-state`) y de `guestGuard` para las rutas. Este change no define ni modifica estándares.

## Impact

- **Endpoints:** no agrega ni modifica ninguno. Consume `POST /api/auth/recovery` y `POST /api/auth/recovery/confirm` tal como están y ya cumplen el contrato (`200` con `data` nulo; `400 VALIDATION_FAILED` con `details`; `400 VERIFICATION_CODE_INVALID` en confirmar). No afecta `docs/api.md` ni `scripts/e2e-api.ps1`.
- **Frontend:** `core/auth/auth-api.service.ts` (métodos de recuperación y su spec), dos páginas nuevas en `features/auth/pages` con sus specs, `auth.routes.ts` (ambas con `guestGuard`) y `login-page` (enlace, mensaje de éxito, destino por defecto).
- **Backend:** ninguno.
- **Documentación:** `docs/ops-admin-recovery.md` (el paso 4 del primer administrador deja de depender de la API) y la nota de dependencia en `docs/orden-de-implementacion.md` para que #9 mueva el destino del login a `/`.
- Los códigos se entregan por el canal configurado (`APP_VERIFICATION_SENDER`, ver el change archivado `add-placeholder-verification-sender`). En el piloto es el canal provisional por log: un operador lee `VERIFICATION_CODE` y se lo entrega a la persona. Con `add-sms-verification-provider` llegan automáticamente, sin cambios en estas pantallas.
- Es requisito de `add-admin-mfa-totp` y del primer ingreso de un administrador creado con `bootstrap-platform-admin`.

## Configuración para producción

No requiere. Usa la configuración del canal de entrega de códigos ya definida.

## Pendientes

Ninguno.
