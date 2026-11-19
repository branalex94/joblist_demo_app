# Design

## Context

Motivación y decisiones de producto: ver `proposal.md`. Estado actual del código que condiciona el diseño:

- `TokenSessionService.issue` guarda un `RefreshToken` con `expiresAt = ahora + 7 días` y `refresh` rota el token, de modo que la sesión se desliza sin límite. Ya lee la cuenta con sus roles en cada renovación y revoca todas las sesiones si la cuenta no está activa.
- `JwtService` emite el token de acceso con una vigencia única (`security.jwt.access-token-ttl`, 1 h) y los roles dentro del token.
- `JwtAuthFilter` **ya consulta la cuenta en cada petición** (estado `ACTIVE`, suspensión vencida) pero toma los roles del token. Por eso una cuenta suspendida o inactiva pierde el acceso de inmediato; lo que no se corrige hoy es el cambio de roles.
- Todos los controladores con `@PreAuthorize` están bajo `/api/admin/**`, y `WebSecurityConfig` ya exige `MODERATOR` o `ADMIN` en esa ruta.
- `UserAccountRepository.findWithRolesById` carga los roles con `@EntityGraph`; `findById` no (con `open-in-view=false` los roles no se pueden leer después).
- Frontend: `SessionService` guarda el token de acceso en memoria y el renovable en `sessionStorage`; `authInterceptor` renueva ante un `401` y reintenta una vez. Si la renovación falla limpia la sesión pero **no redirige**: la persona queda en una pantalla sin sesión hasta que navega.
- `V1` y `V2` de Flyway existen: la migración de este change es `V3`.

## Goals / Non-Goals

**Goals:**
- Acotar la sesión privilegiada por inactividad, por duración absoluta y por vigencia del token de acceso.
- Que un cambio de rol afecte a las rutas administrativas en la siguiente petición.
- Que el frontend lleve a la persona al inicio de sesión con un mensaje claro cuando la sesión vence.

**Non-Goals:**
- Consultar el estado de la sesión (la fila `refresh_tokens`) en cada petición: ver decisión 4.
- Cambiar la duración de las sesiones no privilegiadas ni la lectura de roles fuera de `/api/admin/**`.
- Cuenta atrás visible o aviso previo al vencimiento en la interfaz, y "cerrar sesión en todos los dispositivos".
- MFA: lo cubre `add-admin-mfa-totp`, que reutiliza esta sesión corta.

## Decisions

### 1. Ventana de inactividad = vigencia de la credencial renovable
Para una cuenta privilegiada, la credencial renovable emitida vence en `min(ahora + inactividad, inicioDeSesión + tope)`. No se guarda un "último uso": la renovación es el único evento de actividad que ve el servidor, y con un token de acceso de 5 minutos toda persona activa renueva al menos cada 5 minutos, así que la inactividad se detecta con una precisión de unos 5 minutos.
*Alternativa descartada:* registrar `last_seen_at` en cada petición. Escribe en la base en cada llamada para ganar solo precisión que la política (15 min) no necesita.

### 2. Los roles que mandan son los de la cuenta al renovar, y el tope se evalúa para cuentas privilegiadas
`refresh` ya carga la cuenta con roles. Se decide con ellos, no con los del token anterior:
- Cuenta privilegiada: además de `expiresAt`, exige `createdAt + inactividad > ahora` y `inicioDeSesión + tope > ahora`. La primera condición cubre a quien fue ascendido con una credencial de 7 días; las sesiones anteriores al cambio quedan acotadas sin migrar sus fechas de vencimiento.
- Cuenta no privilegiada: sin cambios.
Cualquier rechazo lanza `InvalidRefreshTokenException` (`401 INVALID_REFRESH_TOKEN`). No se revocan las demás sesiones de la cuenta por un vencimiento por inactividad: es un vencimiento normal, no un indicio de robo (a diferencia de reutilizar un token revocado, que ya revoca todo).
El orden actual (comprobar `expiresAt`, cargar la cuenta con roles, validar su estado) se conserva y la comprobación de la sesión privilegiada se agrega después de validar el estado de la cuenta: no hace falta una segunda lectura. Una credencial ya vencida se rechaza antes de cargar la cuenta, como hoy.
*Alternativa descartada:* un `ErrorCode` nuevo (`SESSION_EXPIRED`). El mensaje existente ya dice que la sesión no es válida o venció, y distinguir "venció por inactividad" de "revocada" no cambia lo que hace el cliente. Se evita además dar al atacante una pista más sobre el estado de una credencial.

### 3. Inicio de sesión absoluto en `refresh_tokens.session_started_at`
Columna nueva `session_started_at timestamptz NOT NULL`. `login` la fija a `ahora`; cada rotación la copia del token que reemplaza. Migración `V3__add_refresh_token_session_start.sql`: agregar la columna con `DEFAULT now()` (así el código anterior, si hay que revertir el despliegue, sigue pudiendo insertar), rellenar las filas existentes con `created_at` y dejarla `NOT NULL`. La entidad `RefreshToken` recibe el campo en el constructor (el de cuatro argumentos desaparece: se corrigen sus usos).

### 4. Margen del token de acceso: se acepta
Un token de acceso privilegiado sigue siendo válido hasta 5 minutos después de un cierre de sesión o de una revocación general. No se agrega una consulta de sesión en cada petición porque el filtro **ya** recarga la cuenta en cada petición, de modo que lo que importa para el riesgo (suspensión, cuenta inactiva, cambio de rol en rutas administrativas) tiene efecto inmediato; el margen solo cubre el cierre de sesión y el cambio de contraseña, y se reduce de 1 h a 5 min. Para el piloto cerrado es proporcionado. Si se quiere eliminar, bastaría llevar un contador de versión de sesión en la cuenta y compararlo en el filtro: queda como evolución, no como parte de este change.

### 5. Roles desde la base de datos en `/api/admin/**`
`JwtAuthFilter` usa `findWithRolesById` en lugar de `findById` cuando la ruta empieza por `/api/admin/` y construye las autoridades con los roles de la cuenta; en las demás rutas conserva los del token (sin consulta adicional ni cambio de comportamiento). Es una sola consulta por petición en ambos casos. `WebSecurityConfig` y los `@PreAuthorize` no cambian. El punto de decisión es una comprobación de ruta en el filtro; no se crea un segundo mecanismo de autorización.
*Alternativa descartada:* leer siempre de la base. Cambia el comportamiento de todo el sistema (roles de `EMPLOYER`, etc.) fuera del alcance acordado.

### 6. Vigencia del token de acceso por rol
`JwtService.createAccessToken(subject, roles)` elige 5 min o 1 h según `roles` contenga `ADMIN` o `MODERATOR`. Una constante compartida con la lista de roles privilegiados (un único lugar, usado también por `TokenSessionService`) evita duplicarla.

### 7. Configuración y validación al iniciar
Se agrupan en un `@ConfigurationProperties("security.session.privileged")` (`idle-timeout`, `absolute-lifetime`, `access-token-ttl`) con los valores por defecto del proposal y validación en el arranque: positivos, `idle-timeout > access-token-ttl` y `absolute-lifetime >= idle-timeout`. Las propiedades existentes (`security.jwt.*`) siguen rigiendo a los demás usuarios. Se documentan en `application.properties` y en `docs/deploy-render.md`.

### 8. Frontend: vencimiento detectado en `SessionService` y redirección en el interceptor
- `SessionService` expone la señal `sessionExpired`. Se activa cuando una renovación **con credencial guardada** recibe `401` (en `refreshAccessToken` y por tanto también en `restore()`), y se consume (lee y reinicia) en el inicio de sesión. Si no había credencial no se activa: un visitante sin sesión no ve el mensaje.
- `authInterceptor`, al fallar la renovación con `sessionExpired` activo, navega a `/login` con `returnUrl` igual a la ruta actual y propaga el error. Hoy no redirige; este es el cambio de comportamiento. No se navega desde `/login` ni desde las rutas de autenticación para no crear bucles.
- `LoginPageComponent` muestra el mensaje con `role="status"` (mismo patrón que el de contraseña recuperada) y conserva el uso de `returnUrl` que ya existe.
- El estado se guarda en memoria del servicio, no en la URL, igual que `passwordRecovered`.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API (`api-contract`) | No se agregan ni cambian endpoints ni formas de respuesta. `POST /api/auth/refresh` conserva `ApiResponse<TokenPair>`; sus errores siguen siendo `401 INVALID_REFRESH_TOKEN` y `400 VALIDATION_FAILED`; las rutas administrativas siguen emitiendo `401 UNAUTHENTICATED` y `403 ACCESS_DENIED` por el sobre. Sin `ErrorCode` nuevos, así que `docs/api.md` solo gana una nota. |
| Migraciones Flyway (`docs/database-migrations.md`) | `V3` versionada; sin cambios manuales de esquema; `SchemaMigrationTest` la cubre. |
| Una prueba por archivo de lógica | Cambian `TokenSessionService`, `JwtService`, `JwtAuthFilter`, la nueva clase de configuración y `SessionService`/`authInterceptor`/login: cada uno tiene su prueba (ver `tasks.md`). |
| `docs/frontend_conventions.md` | Cambios en servicios y componentes existentes; sin pantallas nuevas; archivos HTML y CSS externos y estados de carga/mensajes como los del login actual. |
| Spec `user-auth` | Los requisitos nuevos y el modificado de la sesión viven en el delta de este change. |

Sin desviaciones del contrato ni de los patrones vigentes. Otros changes activos: `add-admin-mfa-totp` reutiliza la sesión corta y su desafío de segundo factor se diseñará sobre esta (sin conflicto, no depende de ella); `add-admin-company-verification-ui` y demás pantallas administrativas se benefician sin cambios.

## Risks / Trade-offs

- [Sesiones de administración que vencen cada 15 min de inactividad pueden fastidiar a quien revisa casos largos] → los valores son configurables por variable de entorno; la renovación es transparente mientras haya actividad.
- [Una credencial renovable de usuario común de 7 días pasa a rechazarse al ascender a esa cuenta] → es el comportamiento buscado; la persona vuelve a iniciar sesión una vez.
- [Margen de 5 min tras cerrar sesión o cambiar la contraseña] → aceptado (decisión 4); el cierre de sesión y la recuperación siguen revocando todas las credenciales renovables.
- [La detección de inactividad tiene una precisión de ~5 min] → aceptado (decisión 1); la ventana efectiva es de 15 min más, como máximo, esos 5.
- [Reutilizar un token de acceso de 5 min con reloj del cliente desfasado] → la validación usa el reloj del servidor; el cliente solo reacciona al `401`.
- [Refactor del constructor de `RefreshToken` y de `TokenSessionService` rompe pruebas existentes] → se actualizan en la misma tarea que el cambio (`TokenSessionServiceTest`, `BootstrapAdminScriptTest`, `AccountAuthServiceTest`).

## Migration Plan

1. Desplegar backend y frontend juntos (el frontend nuevo maneja la redirección; el viejo seguiría funcionando pero sin mensaje).
2. Flyway aplica `V3` al arrancar: las sesiones existentes toman su `created_at` como inicio y, si son de cuentas privilegiadas, se rechazan en la siguiente renovación cuando pasen de 15 min; el administrador inicia sesión de nuevo.
3. Rollback: revertir el despliegue; la columna adicional no estorba al código anterior porque tiene valor por defecto. No se revierte la migración.
