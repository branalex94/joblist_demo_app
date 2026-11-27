## Context

Motivación y alcance en `proposal.md`. Estado actual verificado en el código:

- `ModerationService` ya aplica acciones sobre cuentas (`suspendAccount`, `restoreAccount`): validan el motivo, protegen a los administradores, registran la acción en `moderation_actions` (`audit`) y avisan con un `ModerationNotice` (`notice`). `moderation_actions.action` es texto libre y `ModerationNotice` admite cualquier acción para el objetivo `USER`, así que `WARN` no necesita migración.
- `ModerationActionRequest` (`reason`, `@NotBlank @Size(max = 1000)`) coincide con el largo de las columnas `reason` del historial y de los avisos.
- `protectAdministrator` mezcla dos reglas de la **suspensión**: solo un administrador suspende a otro (`ADMIN_SUSPENSION_FORBIDDEN`, «…puede suspender a otro administrador») y nunca a la última cuenta administradora activa (`LAST_ACTIVE_ADMIN`, con bloqueo de escritura). La segunda no tiene sentido al advertir, y el mensaje de la primera habla de suspender.
- `AccountManagementResponse` lo arma la función estática `AccountAdministrationService.response` y lo devuelven `GET /admin/accounts`, `PATCH …/suspension` y `PATCH …/restore`. `AccountAdministrationService` y `AdminAccountController` viven en `auth`.
- **La dependencia entre paquetes es de `moderation` hacia `auth`**, nunca al revés (`auth` no importa nada de `moderation`; 11 archivos de `moderation` importan `auth`). `ModerationActionRepository` está en `moderation`, así que `auth` no puede contar advertencias.
- `moderation_actions` solo tiene la clave primaria como índice y guarda `target_id` como texto. `PageRequests.resolve(pageable, DEFAULT_SORT)` rechaza con 400 un `sort` fuera de su lista por defecto.
- La pantalla de cuentas (`admin-users-page`) tiene un solo campo de motivo compartido por «Suspender» y «Restaurar», muestra todos los errores en un mensaje general y apaga el indicador en `error` y en `complete`, no con `finalize()`.

## Goals / Non-Goals

**Goals:** advertir, dejar constancia, avisar y contar, con una sola fuente de la verdad (el historial) y sin tocar el modelo de datos.

**Non-Goals:** el nivel de sanción y si una advertencia manual avanza la escalera (#17), advertir al resolver un reporte, exigir o mostrar la lectura de la advertencia, y un índice sobre el historial (ver «Fuera de alcance» del proposal).

## Decisions

### 1. Una advertencia es una fila `WARN` del historial más un aviso

`ModerationService.warnAccount(actor, accountId, reason)` hace todo en una transacción: valida el motivo, carga la cuenta (`404 ACCOUNT_NOT_FOUND`), aplica la protección de administradores (decisión 3), guarda `ModerationAction(actor, "USER", id, "WARN", motivo, ahora)` y el `ModerationNotice` `USER` / `WARN` con el mismo motivo. No cambia el estado de la cuenta ni cierra sus sesiones. El motivo se guarda recortado, como en las demás acciones.

*Alternativas descartadas:*
- **Una tabla `user_warnings`:** una segunda fuente de verdad junto al historial, con migración y con el riesgo de que no coincidan.
- **Una columna `warning_count` en `user_accounts`:** dos fuentes de verdad y una migración; además #17 agrega su propia columna de nivel, y juntar ambas es una decisión de #17.

### 2. `POST /admin/accounts/{id}/warnings` responde la acción registrada

Va en `AdminModerationController`, junto a la suspensión y la restauración (`@PreAuthorize` `ADMIN` o `MODERATOR` de la clase), con `@ResponseStatus(CREATED)`, cuerpo `ModerationActionRequest` y retorno `ApiResponse<ModerationActionResponse>`.

Es un `POST` y no un `PATCH` porque crea un registro nuevo y una cuenta puede tener muchos, a diferencia de suspender o restaurar, que cambian su estado. El contrato pide `201` con el recurso que se creó; ese recurso es la acción, y `ModerationActionResponse` ya es el objeto con que el historial la muestra (`GET /admin/actions`), así que se reutiliza y se extrae su construcción a una función compartida en lugar de repetir la conversión.

### 3. Protección de administradores propia de la advertencia

Una función aparte en `ModerationService`: si la cuenta advertida tiene el rol `ADMIN` y el actor no es administrador, se lanza `ADMIN_WARNING_FORBIDDEN` (`403`, «Solo un administrador puede advertir a otro administrador.»). El rol del actor se lee de la base de datos con `isAdministrator`, igual que en la suspensión. No hay bloqueo de escritura ni regla de «última cuenta administradora activa».

*Alternativas descartadas:*
- **Reutilizar `protectAdministrator`:** bloquearía advertir a la única administradora activa y tomaría bloqueos de escritura sin necesidad, y su mensaje (`ADMIN_SUSPENSION_FORBIDDEN`) habla de suspender.
- **Permitir que cualquiera advierta a cualquiera:** rompe la jerarquía que ya existe para suspender, y una advertencia queda en el historial de la cuenta administradora.

### 4. El conteo sale del historial, con una consulta agrupada por página

En `ModerationActionRepository`:

- `countByTargetTypeAndTargetIdAndAction(String targetType, String targetId, String action)` para una cuenta (suspensión y restauración).
- Una consulta agrupada para una página de cuentas: `select a.targetId, count(a) from ModerationAction a where a.targetType = 'USER' and a.action = 'WARN' and a.targetId in :ids group by a.targetId`, con los identificadores como texto y la lista siempre con valores (si la página está vacía no se consulta). Ninguna consulta recibe parámetros opcionales, así que no llegan nulos sin tipo a PostgreSQL.

No hay índice: con 20 cuentas por página y el volumen de un piloto cerrado el costo es despreciable, y el índice por tipo y objetivo lo trae #18, que filtra el historial por tipo de objetivo.

*Alternativa descartada:* contar con una consulta por cuenta (N+1 por página).

### 5. El listado de cuentas pasa de `auth` a `moderation`

`AccountAdministrationService` y `AdminAccountController` se mueven a `moderation.application` y `moderation.api` **sin cambiar la ruta ni el nombre de las clases** (`GET /api/admin/accounts` sigue igual). El servicio deja de ser una función estática: `response(UserAccount)` cuenta las advertencias con el repositorio del historial, y `all(pageable)` arma la página con una sola consulta agrupada (decisión 4). `ModerationService` lo inyecta y lo usa en suspender y restaurar, de modo que las tres respuestas devuelven el mismo objeto con `warningCount`. `AccountManagementResponse` se queda en `auth.dto` y gana `long warningCount`.

Se mueven con sus pruebas (`AccountAdministrationServiceTest` y `AdminAccountControllerTest`), que pasan de `auth` a `moderation`.

*Alternativas descartadas:*
- **Un puerto en `auth` que implemente `moderation`** (interfaz que `auth` define y `moderation` cumple): invierte la dependencia con un patrón que el proyecto no usa; habría que documentarlo como estándar y aplicarlo en todo su alcance, por un solo conteo.
- **Que `auth` importe el repositorio de `moderation`:** rompe la dirección de dependencia que el resto del código respeta.
- **Un campo `warningCount` solo en el listado:** el contrato pide un único DTO por recurso, y suspender y restaurar devuelven la misma cuenta.

### 6. Frontend: cuentas con advertencias y la página corregida

- `AdminAccount` gana `warningCount`; `AdminApiService.warnAccount(id, reason)` envía `POST /admin/accounts/{id}/warnings` y entrega la acción registrada (si el historial ya tiene un tipo para ella se reutiliza).
- `admin-users-page`: cada cuenta muestra «Advertencias: N» y, si no está suspendida, «Advertir» junto a «Suspender»; una suspendida ofrece «Restaurar». Usa el campo de motivo que la página ya tiene.
- **Se corrige lo que la página incumple, porque se toca** (puntos 12 y 13 de `docs/frontend_conventions.md`): `finalize()` en cada llamada, el error del motivo bajo el campo («Escribe el motivo de la advertencia.»; para suspender y restaurar, «Escribe el motivo de la acción.») y el error general junto a las acciones, no solo arriba de la pantalla.
- Tras advertir con éxito se suma una advertencia al conteo de esa cuenta en la lista, sin volver a pedirla; el servidor sigue siendo la fuente y el conteo se corrige al recargar.
- `core/moderation/notice-labels.ts`: `USER` / `WARN` se rotula «Recibiste una advertencia de moderación», y se agrega a la lista de combinaciones que el backend emite en su spec.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato: `ApiResponse<T>` en la firma | `POST` devuelve `ApiResponse<ModerationActionResponse>` y el listado `ApiResponse<PageResponse<AccountManagementResponse>>`; `EnvelopeCoverageTest` los recorre |
| `POST` que crea → `201` con el recurso | `@ResponseStatus(CREATED)` y la acción registrada, el mismo objeto que `GET /admin/actions` |
| Colección paginada en la base, orden por defecto con `id` y lista blanca de `sort` | `GET /admin/accounts` conserva `PageRequests.resolve(pageable, Sort.by("id"))`; solo cambia el objeto de cada elemento |
| Sin parámetros opcionales hacia PostgreSQL | Las consultas de conteo reciben valores siempre presentes y la lista de identificadores no se consulta vacía |
| Entradas inválidas → 400, nunca 500 | Motivo ausente, en blanco o largo → `VALIDATION_FAILED`; identificador no numérico → `INVALID_PARAMETER` |
| Errores con `code` del catálogo y documentados | `ADMIN_WARNING_FORBIDDEN` (`403`) en `ErrorCode` y `docs/api.md`; `ErrorCatalogDocTest` |
| Roles del actor leídos de la cuenta | `isAdministrator`, como en la suspensión |
| Dirección de dependencia entre paquetes | `moderation` conoce `auth`; el listado y su servicio pasan a `moderation`, sin patrones nuevos |
| Un archivo de lógica de negocio, un archivo de prueba | `ModerationServiceTest`, `AccountAdministrationServiceTest` (movido), `ModerationActionRepositoryIntegrationTest` y las pruebas de contrato |
| Frontend: `finalize()` (12), errores donde se mira (13), estados de carga (11) | Ver decisión 6; la página se corrige en este change |
| Reutilizar (punto 7) | `ModerationActionResponse`, `ModerationActionRequest`, `notice`/`audit` y el campo de motivo de la página |
| Formato de HTML y CSS | Prettier por sección y `format:check` final |

No hay desviaciones del contrato ni patrones nuevos que documentar como estándar.

## Risks / Trade-offs

- **[El conteo recorre el historial sin índice]** → Con 20 cuentas por página y un piloto cerrado es trivial; #18 agrega el índice cuando filtre el historial. Si el volumen creciera antes, el índice es una migración aparte y no cambia nada de lo demás.
- **[La pantalla suma uno al conteo sin volver a pedirlo]** → Si dos moderadores advierten a la vez, el conteo local queda atrasado hasta recargar; el servidor siempre tiene el valor correcto, y la pantalla no lo usa para decidir nada.
- **[Mover el listado toca archivos y pruebas de `auth`]** → Es un movimiento sin cambio de comportamiento: misma ruta, mismos nombres y las pruebas se mueven con él; `EnvelopeCoverageTest` y el e2e lo vigilan.
- **[`ModerationService` crece en dependencias]** → Se agrega una (el servicio de cuentas). Partir `ModerationService` es otro change.
- **[Advertir a una cuenta suspendida deja un aviso que solo verá al restaurarse]** → Es inocuo y consistente con el historial; prohibirlo agregaría un código de error sin que lo pida nadie.
- **[Un administrador puede advertirse a sí mismo]** → Sin efecto práctico; el motivo queda en el historial. No se agrega una regla por un caso que no daña.

## Migration Plan

Sin migraciones ni configuración. Backend y frontend se despliegan juntos (la pantalla usa el endpoint y el campo nuevos); un frontend viejo contra el backend nuevo sigue funcionando, porque `warningCount` es un campo extra. Reversión: revertir el código; las filas `WARN` ya registradas quedan en el historial y se ignoran.

## Open Questions

- Ninguna que cambie specs o tareas. Si #17 decide que la advertencia manual avanza el nivel, la acción `WARN` ya existe y solo se le suma esa lógica.
