# Proposal

## Why

No existe ningún mecanismo para crear el primer administrador: no hay semilla, runner ni endpoint. Sin un `ADMIN`, ninguna pantalla administrativa es usable en producción (moderación, verificación de empresas, categorías). Tampoco hay forma de recuperar el acceso administrativo si todos los administradores quedan bloqueados, suspendidos o pierden su teléfono. Hoy ni siquiera `MODERATOR` puede asignarse desde la aplicación: `grantRole` solo se usa para `EMPLOYER`.

## Decisiones confirmadas

- El primer administrador se crea con un **script SQL** ejecutado a mano por un operador con acceso a la base de datos.
- **La contraseña final la fija el propio administrador** con el flujo de recuperación de contraseña: el script deja la cuenta con una clave inutilizable, el administrador pide un código desde "¿Olvidaste tu contraseña?" y el operador le entrega el código que aparece en el log (canal provisional de `add-placeholder-verification-sender`). No hay contraseña temporal, ni indicador `mustChangePassword`, ni pantalla de cambio forzado.
- Debe existir un procedimiento de recuperación para el caso en que nadie pueda entrar a la administración.
- El diseño debe ser compatible con un futuro modelo multi-tenant: una instancia por entidad pública (alcaldías, SENA), cada una con su propio `ADMIN` (ver `support-per-entity-deployment`).

## What Changes

- Agregar un script SQL **idempotente** (`ops/sql/bootstrap-admin.sql` o similar), parametrizado por teléfono (y nombre al crear), con cuatro modos explícitos:
  - **Crear:** si la cuenta no existe, la crea `ACTIVE`, con teléfono verificado, rol `ADMIN` y un `password_hash` que nunca coincide con ninguna contraseña.
  - **Promover:** si la cuenta existe, agrega el rol `ADMIN` sin tocar su contraseña, estado ni sesiones.
  - **Recuperar (*break-glass*):** garantiza el rol `ADMIN`, reactiva la cuenta, invalida su contraseña actual y revoca sus sesiones (`refresh_tokens`); el administrador recupera el acceso con el mismo flujo del código. También sirve para restablecer una cuenta bloqueada.
  - **Bloquear (cuenta comprometida):** suspende la cuenta, revoca sus sesiones y le quita el rol `ADMIN`. No depende de la cuenta afectada ni de la regla del último administrador, así que sirve aunque sea la única. Para volver a darle acceso se usa *recuperar*.
  - Por defecto el script **no cambia nada**: muestra lo que haría y solo aplica los cambios con una confirmación explícita.
  - En todos los modos registra la acción en el historial de moderación con actor `SYSTEM_BOOTSTRAP`.
  - El modo *reiniciar MFA* lo agrega `add-admin-mfa-totp`.
- Proteger el acceso administrativo (reglas propuestas, pendientes de confirmar):
  - un `MODERATOR` no puede suspender una cuenta `ADMIN`
  - nadie puede suspender al último `ADMIN` activo
  - las sanciones automáticas no se aplican a cuentas `ADMIN`
- Documentar el primer ingreso y el procedimiento de emergencia (`docs/ops-admin-recovery.md`):
  - quién puede ejecutarlo (operador con acceso a la base de datos)
  - cómo correr el script en cada modo y verificar el resultado
  - cómo entregar el código de recuperación al administrador
- Recomendar operar con al menos 2 administradores (se crean corriendo el script una vez por teléfono).
- Terminología multi-tenant solo en la documentación: administrador de la plataforma (operador técnico) frente a administrador de una entidad. Solo se implementa `ADMIN`.

## Capabilities

### New Capabilities

- `platform-administration`: alta del administrador inicial, protección del acceso administrativo y recuperación de acceso administrativo.

### Modified Capabilities

- `moderation`: las reglas de protección restringen la suspensión de cuentas (requisito «Suspensión de cuentas»): un moderador no suspende administradores, nadie suspende al último administrador activo, y la suspensión automática por reincidencia no se aplica a administradores.

## Impact

- Backend: `ModerationService.suspendAccount` y `ReportService.applyRepeatOffenderRule` (reglas de protección) y una consulta de administradores activos en `UserAccountRepository`. Sin cambios en `UserAccount`, sin migración Flyway y sin endpoints nuevos.
- Frontend: ninguno propio. Depende de `add-password-recovery-ui` para el primer ingreso.
- Operación: nuevo script y documento `docs/ops-admin-recovery.md`.
- Coordinación con `add-automatic-temporary-suspension` (excluir cuentas `ADMIN`) y con `add-admin-moderation-history-ui` (debe tolerar actores que no son un id de cuenta, como `SYSTEM_BOOTSTRAP`).
- El script **no** debe ser una migración de Flyway: contiene datos de una persona y se ejecuta a mano. Flyway solo lee `db/migration`, por lo que el script vive fuera de ella.
- El login de administrador es teléfono y contraseña, sin código: este change no depende del proveedor de SMS.

## Configuración para producción

- Acceso de lectura y escritura a la base de datos de producción para el operador (Render: *External Database URL* o shell) y a los logs del backend para leer el código.
- Teléfono del administrador inicial. No se entrega ninguna contraseña: el script no recibe ni guarda credenciales.
- Ninguna variable de entorno nueva.

## Pendientes

- Ver `docs/TODO.md`: quién será el operador técnico en cada despliegue, y si el administrador de una entidad (alcaldía o SENA) podrá crear a otros administradores desde la UI.
- Confirmar las tres reglas de protección. La salida para el caso de cuenta comprometida es el modo *bloquear* del script, que no depende de la regla del último administrador.
- El endurecimiento de la sesión y el MFA de administrador se tratan en `harden-admin-sessions` y `add-admin-mfa-totp`.
- Cómo se cambia el teléfono de un administrador que lo perdió (hoy: crear otra cuenta `ADMIN` con el teléfono nuevo).
