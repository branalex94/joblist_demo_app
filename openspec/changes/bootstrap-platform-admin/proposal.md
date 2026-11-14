# Proposal

## Why

No existe ningún mecanismo para crear el primer administrador: no hay semilla, runner ni endpoint. Sin un `ADMIN`, ninguna pantalla administrativa es usable en producción (moderación, verificación de empresas, categorías). Tampoco hay forma de recuperar el acceso administrativo si todos los administradores quedan bloqueados, suspendidos o pierden su teléfono.

## Decisiones confirmadas

- El primer administrador se crea con un **script SQL**.
- Debe existir un procedimiento de recuperación para el caso en que nadie pueda entrar a la administración.
- El diseño debe ser compatible con un futuro modelo multi-tenant: entidades públicas (alcaldías, SENA) operando su bolsa local.

## What Changes

- Agregar un script SQL **idempotente** (`ops/sql/bootstrap-admin.sql` o similar), parametrizado por teléfono, que:
  - cree la cuenta si no existe, o promueva una existente al rol `ADMIN`
  - asigne una contraseña temporal (hash BCrypt generado fuera del script) y marque `mustChangePassword`
  - deje la cuenta `ACTIVE` y con teléfono verificado
  - registre la acción en el historial de moderación con actor `SYSTEM_BOOTSTRAP`
- Agregar el indicador `mustChangePassword`: al iniciar sesión con contraseña temporal, la API solo permite cambiar la contraseña.
- Regla de negocio: **no se puede suspender, desactivar ni quitar el rol al último `ADMIN` activo**.
- Documentar el procedimiento de emergencia (*break-glass*):
  - quién puede ejecutarlo (operador con acceso a la base de datos)
  - cómo generar el hash
  - cómo verificar el resultado
  - cómo rotar la contraseña después
- Recomendar operar con al menos 2 administradores.
- **Preparación multi-tenant:** distinguir conceptualmente entre el administrador de la plataforma (operador técnico) y el administrador de una entidad. Por ahora solo se implementa `ADMIN`, pero el script y la documentación usan esa terminología para no tener que rehacerlos.

## Capabilities

### New Capabilities

- `platform-administration`: alta del administrador inicial, protección del último administrador y recuperación de acceso administrativo.

### Modified Capabilities

- `user-auth`: inicio de sesión con contraseña temporal que obliga a cambiarla.

## Impact

- Backend: `UserAccount` (`mustChangePassword`), `AccountAuthService.login`, endpoint de cambio de contraseña, `ModerationService.suspendAccount` y `AccountAdministrationService` (protección del último admin).
- Frontend: pantalla "Cambiar contraseña temporal" tras el login.
- Operación: nuevo script y documento en `docs/` (ej. `docs/ops-admin-recovery.md`).
- Depende de `adopt-database-migrations` si se quiere el script versionado. El script de bootstrap **no** debe ser una migración automática: contiene datos de una persona y se ejecuta a mano.

## Configuración para producción

- Acceso de lectura y escritura a la base de datos de producción para el operador (Render: *External Database URL* o shell).
- Teléfono del administrador inicial y una contraseña temporal (se entrega fuera de banda, nunca se guarda en el repositorio).
- Ninguna variable de entorno nueva.

## Pendientes

- Ver `docs/TODO.md`: quién será el operador técnico en cada despliegue, y si el administrador de una entidad (alcaldía o SENA) podrá crear a otros administradores desde la UI.
