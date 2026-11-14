# Design

## Context

Ver `proposal.md` (Why y Decisiones confirmadas) y los specs `platform-administration` y `moderation`. Estado actual relevante:

- Los roles viven en `account_roles (account_id, role)` con clave primaria compuesta y `CHECK` sobre `USER, EMPLOYER, MODERATOR, ADMIN`. `grantRole` solo se usa para `EMPLOYER`: no hay ninguna vía en la aplicación para crear `MODERATOR` o `ADMIN`.
- El `PasswordEncoder` es `BCryptPasswordEncoder(12)` sin prefijos. `AccountUserDetailsService` entrega el `password_hash` tal cual a Spring Security.
- El login es teléfono y contraseña, sin código. La recuperación (`/auth/recovery` y `/auth/recovery/confirm`) funciona para cualquier cuenta existente, cualquiera sea su estado, y al confirmar revoca todas las sesiones. Los códigos salen por el canal configurado; en el piloto, el log (change archivado `add-placeholder-verification-sender`).
- `AccountAuthService` guarda el teléfono tal como se escribió, solo con `trim()`: `+573001112233` y `573001112233` son cuentas distintas.
- `moderation_actions.actor_id` es un `varchar(36)` libre (no una clave foránea) y `action` un `varchar(40)` sin `CHECK`: admiten `SYSTEM_BOOTSTRAP` y acciones nuevas sin migración.
- `ModerationService.suspendAccount(actor, ...)` recibe el id de la cuenta que actúa como texto y no comprueba roles. `ReportService.applyRepeatOffenderRule` ya suspende automáticamente de forma permanente tras cinco reportes posteriores a una suspensión temporal.
- Flyway solo lee `backend/src/main/resources/db/migration`; la prueba `SchemaMigrationTest` levanta PostgreSQL 16 con Testcontainers (se omite sin Docker).
- No existe un directorio `ops/`.

## Goals / Non-Goals

**Goals:**
- Que un operador con acceso a la base de datos pueda crear, promover, recuperar y bloquear administradores sin código nuevo en la aplicación ni endpoints.
- Que ninguna operación del script reciba o guarde una contraseña.
- Que equivocarse de teléfono o de modo no cause daños: vista previa por defecto y validación antes de escribir.
- Que la aplicación no pueda dejar la plataforma sin administradores por una acción ordinaria de la interfaz.

**Non-Goals:**
- Una interfaz o API para crear administradores o moderadores (queda como pendiente en `docs/TODO.md`).
- MFA y sesiones cortas: los cubren `add-admin-mfa-totp` y `harden-admin-sessions`.
- Cambiar la forma en que se normalizan los teléfonos.
- Restringir la propia suspensión de un administrador cuando quedan otros activos.
- Avisos (`ModerationNotice`) al administrador afectado por una operación del script.

## Decisions

### 1. Un único script `ops/sql/bootstrap-admin.sql` para `psql`, con el modo como parámetro obligatorio

Se ejecuta con variables de `psql`: `-v mode=create|promote|recover|block -v phone=... [-v full_name=...] [-v apply=yes]`. Usa `:'phone'` para que `psql` cite los valores como literales. Con `ON_ERROR_STOP`, todo ocurre en una transacción y un modo desconocido, un parámetro faltante o un teléfono fuera de `\+?[1-9]\d{7,14}` (el mismo patrón que la aplicación) abortan antes de escribir.

*Alternativas descartadas:*
- *Un archivo por modo:* reduce el riesgo de correr el equivocado, pero duplica la validación y el registro de auditoría; el modo obligatorio y la vista previa por defecto cubren ese riesgo.
- *Un `CommandLineRunner` o endpoint de la aplicación:* añade superficie de ataque y código que vive en producción para una tarea que se hace una vez; contradice la decisión de usar un script.
- *Una migración de Flyway:* contiene datos de una persona y se aplicaría sola en cada entidad.

### 2. Vista previa por defecto; solo `apply=yes` confirma

Sin `apply=yes` el script hace todo dentro de la transacción, muestra el estado de la cuenta antes y después y termina con `ROLLBACK`. Con `apply=yes` termina con `COMMIT`. Un teléfono mal escrito en el alta crearía un administrador verificado cuyo dueño, cualquiera que sea, podría fijar su contraseña por recuperación; la vista previa da una oportunidad de verlo antes de que ocurra.

### 3. Contraseña inutilizable: un valor que no es un hash BCrypt válido

Al crear o recuperar, `password_hash` queda con un texto fijo que no cumple el patrón de BCrypt (`!UNUSABLE`). `BCryptPasswordEncoder.matches` devuelve `false` para un hash inválido (y escribe una advertencia), por lo que el login responde 401 como con una contraseña errada. Cabe en `varchar(100)` y no depende de extensiones de PostgreSQL.

*Alternativas descartadas:* generar un hash BCrypt de una contraseña aleatoria descartada (en SQL exigiría `pgcrypto`, que no siempre está disponible) y dejar el hash vacío (`NOT NULL` lo permite, pero un valor explícito comunica la intención). Una prueba verifica que el valor no provoca un error 500 en el login.

### 4. Semántica de cada modo

| Modo | Cuenta no existe | Cuenta existe | Efecto |
|---|---|---|---|
| `create` | la crea `ACTIVE`, teléfono verificado, roles `USER` y `ADMIN`, contraseña inutilizable | si ya es `ADMIN`: sin cambios. Si no: error que indica `promote` | requiere `full_name` |
| `promote` | error | agrega `ADMIN` | no toca contraseña, estado ni sesiones |
| `recover` | error | garantiza `ADMIN`, pone `ACTIVE` (limpia suspensión), contraseña inutilizable, revoca `refresh_tokens` | sirve también para restablecer una cuenta bloqueada |
| `block` | error | `SUSPENDED` permanente con razón, quita `ADMIN` (conserva el resto), revoca `refresh_tokens` | no depende de la regla del último administrador |

`recover` también agrega `ADMIN` si falta, de modo que restablecer una cuenta bloqueada es un solo paso (con `promote` no bastaría: no toca el estado). `terms_accepted_at` se deja como está: aceptar términos en nombre de una persona sería indebido, y un administrador no lo necesita para operar.

### 5. Revocar sesiones como lo hace la aplicación

`refresh_tokens.subject` guarda el id de la cuenta como texto. El script marca `revoked = true` donde `subject = <id>::text`, igual que `revokeAllBySubject`. Los tokens de acceso ya emitidos siguen siendo válidos hasta vencer (hasta 1 h); esa limitación se reduce con `harden-admin-sessions`. En `block`, el filtro JWT rechaza la cuenta suspendida en la siguiente petición, de modo que el efecto es inmediato aunque el token siga vigente.

### 6. Auditoría con las mismas columnas que ya usa el historial

Cada operación aplicada inserta en `moderation_actions`: `actor_id = 'SYSTEM_BOOTSTRAP'`, `target_type = 'USER'`, `target_id` el id de la cuenta, `action` en `ADMIN_CREATED`, `ADMIN_PROMOTED`, `ADMIN_RECOVERED` o `ADMIN_BLOCKED`, y un `reason` fijo en español que nombra el modo. Se inserta dentro de la misma transacción, así que no hay historial sin cambio ni cambio sin historial. `add-admin-moderation-history-ui` deberá mostrar actores que no son un id de cuenta.

### 7. Pruebas del script con `psql` dentro del contenedor de Testcontainers

La prueba `BootstrapAdminScriptTest` (se omite sin Docker, como `SchemaMigrationTest`) arranca la aplicación sobre un PostgreSQL vacío para que Flyway cree el esquema real, copia el script al contenedor y lo ejecuta con `psql` (`execInContainer`), y comprueba el resultado con la aplicación (repositorios y `AccountAuthService`). Así el script se rompe en el mismo momento en que cambie el esquema, y el primer ingreso se prueba de punta a punta: alta, intento de login rechazado, recuperación con el código capturado y login exitoso.

*Alternativa descartada:* ejecutar el SQL con JDBC. Las variables y los `\if` son de `psql`, no de SQL, y se quedaría sin probar justo lo que ejecuta el operador.

### 8. Reglas de protección en el servicio, con el rol del actor leído de la base de datos

`ModerationService.suspendAccount` carga la cuenta que actúa (`findWithRolesById`) en lugar de confiar en el token, y aplica en este orden:

1. Si el destino tiene `ADMIN` y el actor no: `403`.
2. Si el destino tiene `ADMIN` y está `ACTIVE`: obtiene con bloqueo pesimista de escritura las cuentas `ADMIN` activas (ordenadas por id para evitar interbloqueos); si el destino es la única: `409`.
3. Aplica la suspensión como hasta ahora.

El bloqueo cierra la carrera «dos administradores se suspenden a la vez»: sin él, ambas transacciones verían dos activos y las dos suspensiones se aplicarían. La consulta vive en `UserAccountRepository` como `@Query` sobre `UserAccount` y sus roles con `@Lock(PESSIMISTIC_WRITE)`; la prueba de integración verifica que PostgreSQL acepta el bloqueo con ese `JOIN`.

*Alternativa descartada:* contar administradores sin bloquear y confiar en que la carrera es improbable. Con pocos administradores, la carrera es más probable de lo que parece y el costo (sin acceso administrativo) es alto.

### 9. La suspensión automática ignora a los administradores

En `ReportService.applyRepeatOffenderRule`, si el destino tiene `ADMIN`, se sale sin suspender. Los reportes quedan abiertos para revisión manual. `add-automatic-temporary-suspension` debe respetar la misma regla (se anota allí).

### 10. Teléfono exacto y documentación del procedimiento

Como el login compara el teléfono tal cual, el runbook indica usar exactamente la cadena que la persona escribirá al iniciar sesión. El resumen del script muestra el teléfono almacenado para comprobarlo. `docs/ops-admin-recovery.md` documenta cada modo, la vista previa, cómo correr `psql` (instalado o con la imagen `postgres:16-alpine`), de dónde sale el código de recuperación y la recomendación de operar con al menos dos administradores.

## Risks / Trade-offs

- **Identidad del primer administrador:** quien controla el teléfono y recibe el código de recuperación se convierte en el administrador. El operador debe comprobar por otro medio que la persona que pide el código es quien debe ser. *Mitigación:* el runbook lo exige y `add-admin-mfa-totp` agrega un segundo factor.
- **Teléfono mal escrito en `create`:** crea un administrador verificado para un número equivocado. *Mitigación:* vista previa por defecto, validación de formato y resumen del resultado.
- **Alta repetida con otro formato de teléfono:** `+57300...` y `57300...` serían dos cuentas. *Mitigación:* el runbook y el resumen; no se cambia la normalización.
- **Token de acceso vigente tras `recover` o `block`:** `recover` revoca las renovaciones, pero un token de acceso ya emitido sigue funcionando hasta vencer. *Mitigación:* en `block` el filtro rechaza la cuenta suspendida; para `recover`, la limitación se reduce con `harden-admin-sessions`.
- **El script se desincroniza del esquema:** una columna nueva `NOT NULL` en `user_accounts` rompería el alta. *Mitigación:* `BootstrapAdminScriptTest` corre contra el esquema real de Flyway.
- **Promover en el script no se refleja en una sesión abierta:** los roles van dentro del token. *Mitigación:* se documenta; la persona obtiene el rol al renovar o iniciar sesión de nuevo.
- **Un administrador puede suspenderse a sí mismo si quedan otros:** se permite; no hay una regla confirmada que lo impida.
- **Quedar sin administradores:** si todo falla, `create` o `recover` restablece el acceso. La plataforma sigue funcionando para usuarios normales mientras tanto.

## Migration Plan

1. Fusionar el change: no hay migración de Flyway ni cambios de esquema.
2. Desplegar el backend con las reglas de protección; son compatibles hacia atrás.
3. Con la plataforma en marcha, el operador ejecuta primero el script en vista previa, revisa el resumen y luego con `apply=yes` para crear el primer administrador (requiere `add-password-recovery-ui` desplegado para el ingreso por pantalla).
4. El operador pide a la persona que solicite la recuperación, lee el código en los logs y se lo entrega.
5. Crear un segundo administrador con el mismo procedimiento.
6. *Rollback:* las reglas de protección se revierten volviendo a la versión anterior; el script no tiene efectos que revertir salvo `block`, que se deshace con `recover`.

## Open Questions

- ¿Debe un administrador poder suspenderse a sí mismo cuando quedan otros activos? Hoy se permite; no cambia specs ni tareas si luego se restringe.
- ¿Conviene un aviso (`ModerationNotice`) al administrador bloqueado o recuperado? No se envía; se puede agregar sin tocar los demás artefactos.
