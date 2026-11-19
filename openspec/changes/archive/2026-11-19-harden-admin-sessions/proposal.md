# Proposal

## Why

Las cuentas `ADMIN` y `MODERATOR` tienen acceso a información sensible y a acciones que afectan a otras personas (suspender cuentas, ocultar ofertas, resolver apelaciones). Hoy sus sesiones son iguales a las de cualquier usuario:

- el token de acceso dura 1 h y trae los roles dentro del token, así que un cambio de rol o una revocación puede tardar hasta una hora en surtir efecto;
- el token de renovación dura 7 días y cada renovación emite uno nuevo con otros 7 días: la sesión se desliza **sin límite**, de modo que una sesión robada que se use con regularidad no vence nunca;
- no hay un tiempo de inactividad corto para cuentas privilegiadas.

Si una cuenta administrativa se compromete o se deja abierta en un equipo compartido, el daño no está acotado.

## Decisiones confirmadas

- Las cuentas privilegiadas (`ADMIN` y `MODERATOR`) tienen una **inactividad máxima de 15 minutos**: si en ese tiempo no hay actividad, la sesión se revoca y hay que iniciar sesión de nuevo.
- Mientras la persona siga activa, la sesión se renueva sin pedir credenciales.
- Los usuarios sin rol privilegiado conservan las duraciones actuales.

## What Changes

- Duración de sesión según el rol:
  - **inactividad** de 15 min para `ADMIN` y `MODERATOR` (la ventana del token de renovación);
  - **tope absoluto** (propuesto: 8 h) desde el inicio de sesión: pasado ese tiempo, la renovación se rechaza aunque haya actividad continua;
  - **token de acceso corto** (propuesto: 5 min) para cuentas privilegiadas.
- El tope absoluto se mantiene a lo largo de las rotaciones de renovación: se guarda el instante de inicio de la sesión y se hereda en cada token nuevo.
- Los roles se leen de la base de datos en las rutas `/api/admin/**` y no del token, para que quitar o cambiar un rol surta efecto en la siguiente petición.
- Al vencer o revocarse la sesión por inactividad, el frontend lleva al inicio de sesión con un mensaje claro y conserva la ruta a la que se quería entrar. Una página abierta sin hacer peticiones simplemente vence por inactividad.
- Los valores son configurables por propiedad, con los de arriba como valores por defecto.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: la sesión de cuentas privilegiadas tiene inactividad máxima, tope absoluto de duración y token de acceso corto, y los roles de rutas administrativas se verifican contra la cuenta actual.

## Impact

- Backend: `TokenSessionService` (ventana por rol y tope absoluto), `JwtService` (duración de acceso por rol), `JwtAuthFilter` (roles desde la base de datos en `/api/admin/**`), `RefreshToken` y la migración que agrega el inicio de sesión (`V2+`).
- Frontend: manejo de sesión vencida e interceptor de renovación con tokens de acceso cortos.
- Datos: columna nueva en `refresh_tokens` para el inicio de la sesión; las sesiones existentes toman su fecha de creación como inicio.
- Sin dependencias externas.
- Relación: lo aprovecha `add-admin-mfa-totp` (el desafío de segundo factor y la sesión corta). No depende de él.

## Configuración para producción

| Propiedad (variable) | Valor inicial | Uso |
|---|---|---|
| `security.session.privileged.idle-timeout` (`SECURITY_SESSION_PRIVILEGED_IDLE_TIMEOUT`) | `PT15M` | Inactividad máxima de cuentas privilegiadas |
| `security.session.privileged.absolute-lifetime` (`SECURITY_SESSION_PRIVILEGED_ABSOLUTE_LIFETIME`) | `PT8H` | Duración máxima de una sesión privilegiada |
| `security.session.privileged.access-token-ttl` (`SECURITY_SESSION_PRIVILEGED_ACCESS_TOKEN_TTL`) | `PT5M` | Vigencia del token de acceso privilegiado |

## Pendientes

- Confirmar el tope absoluto (8 h) y el token de acceso (5 min).
- Si `MODERATOR` debe tener los mismos valores que `ADMIN` o más holgados, por la carga de trabajo de revisar casos.
- Con un token de acceso de hasta 5 min, una sesión revocada puede seguir autorizando peticiones durante ese margen salvo que se verifique el estado de la sesión en cada petición; decidir en el diseño si se acepta ese margen.
