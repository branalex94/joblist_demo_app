# Referencia de API

La API usa el prefijo `/api`. En desarrollo local responde en `http://localhost:8080/api`; con Docker Compose se accede a través de `http://localhost:4200/api` mediante el proxy de Nginx.

Las rutas protegidas reciben `Authorization: Bearer <accessToken>`. El endpoint de login entrega un access token JWT de una hora y un refresh token opaco de siete días. El backend rota y revoca refresh tokens. Toda respuesta usa un sobre JSON único y los errores traen un `code` estable; ver [Respuestas](#respuestas) y [Errores](#errores).

## Cuentas y sesión

| Método | Ruta | Acceso | Uso | Respuesta |
|---|---|---|---|---|
| POST | `/auth/register` | Público | Registrar cuenta | `201`, `data` `{ status }` |
| POST | `/auth/verify-phone` | Público | Confirmar código telefónico | `200`, `data` `null` |
| POST | `/auth/resend-verification` | Público | Reenviar código | `200`, `data` `null` |
| POST | `/auth/login` | Público | Iniciar sesión | `200`, `data` `{ accessToken, refreshToken }` |
| POST | `/auth/refresh` | Público con refresh token | Rotar sesión | `200`, `data` `{ accessToken, refreshToken }` |
| POST | `/auth/logout` | Público con refresh token | Revocar sesión | `200`, `data` `null` |
| POST | `/auth/recovery` | Público | Solicitar recuperación | `200`, `data` `null` |
| POST | `/auth/recovery/confirm` | Público | Confirmar recuperación | `200`, `data` `null` |
| GET, PATCH | `/me` | Cuenta activa | Consultar y actualizar su perfil | `200`, `data` `{ id, fullName, phone, phoneVerified, status, roles }` |
| GET, POST | `/me/company-verification` | Cuenta activa | Consultar o solicitar verificación de empresa. Cuerpo del `POST`: `{ "companyName", "taxId", "checkDigit" }`, con `taxId` solo dígitos (5 a 15, el NIT o RUT sin dígito de verificación) y `checkDigit` un dígito; un valor inválido responde `400 VALIDATION_FAILED` con `details` por campo | `GET` `200` y `POST` `201`, con `data` igual a la solicitud `{ id, accountId, requesterName, companyName, taxId, checkDigit, status, reviewReason, submittedAt, reviewedAt, reviewedBy }` |

**Estados de la verificación de empresa:** `PENDING`, `VERIFIED` (la cuenta tiene el rol `EMPLOYER`), `REJECTED` y `REVOKED` (moderación retiró una verificación vigente: la cuenta pierde el rol `EMPLOYER` y puede volver a solicitar con `POST /me/company-verification`, que reutiliza su fila y la deja en `PENDING`).

`login` y `refresh` no crean un recurso direccionable, por eso responden `200`. `roles` es una lista de textos (por ejemplo `["USER"]`), de modo que el cliente no necesita decodificar el token para conocerlos. Los errores de cada ruta (`409 PHONE_ALREADY_REGISTERED`, `401 INVALID_CREDENTIALS`, `400 VERIFICATION_CODE_INVALID`, `429 VERIFICATION_RESEND_WAIT`, `401 INVALID_REFRESH_TOKEN`…) usan el sobre de [Errores](#errores).

### Duración de la sesión según el rol

| Cuenta | Token de acceso | Credencial renovable | Tope de la sesión |
|---|---|---|---|
| Sin rol `ADMIN` ni `MODERATOR` | 1 hora | 7 días desde su emisión | Ninguno |
| `ADMIN` o `MODERATOR` | 5 minutos | 15 minutos de inactividad desde su emisión | 8 horas desde el inicio de sesión |

Los valores de las cuentas privilegiadas se configuran con `SECURITY_SESSION_PRIVILEGED_IDLE_TIMEOUT`, `SECURITY_SESSION_PRIVILEGED_ABSOLUTE_LIFETIME` y `SECURITY_SESSION_PRIVILEGED_ACCESS_TOKEN_TTL` (ver [deploy-render.md](deploy-render.md)). Cada renovación emite una credencial nueva; el tope de 8 horas se mide siempre desde el login original y no se reinicia. Para las rutas `/admin/**` el servidor usa los roles que la cuenta tiene en ese momento, no los del token.

`POST /auth/refresh` responde siempre `401 INVALID_REFRESH_TOKEN`, sin distinguir el motivo: credencial desconocida o ya usada (revocada), vencida, cuenta suspendida o inactiva, y, solo para cuentas `ADMIN` o `MODERATOR`, más de 15 minutos sin renovar o más de 8 horas desde el login. Ante ese `401` el cliente borra su sesión y lleva a la persona al inicio de sesión. Un cuerpo sin `refreshToken`, vacío o de más de 256 caracteres responde `400 VALIDATION_FAILED` con `details` para `refreshToken`.

## Ofertas, categorías y perfiles laborales

| Método | Ruta | Acceso | Uso |
|---|---|---|---|
| GET | `/categories` | Público | Categorías activas; paginado (pide `size=100` para traerlas todas) |
| GET | `/offers?q=&categoryId=&type=&municipality=&page=&size=` | Público | Buscar ofertas activas, paginadas |
| GET | `/offers/{offerId}` | Público | Detalle de oferta activa; incluye `authorId` (id numérico de la cuenta autora, para reportarla; nunca su teléfono ni su dirección) y `contactEmail` (`null` si la empresa no lo publicó). `GET /offers` también incluye ambos en cada elemento y `GET /offers/mine` incluye `contactEmail` |
| POST | `/offers` | Cuenta activa con teléfono verificado; `type` `JOB` exige además el rol `EMPLOYER` (empresa verificada) | Crear oferta pendiente de revisión; responde `201` con la oferta. `JOB` sin el rol es `403` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`; `SERVICE` no lo exige. `contactEmail` es opcional (correo válido, máximo 254 caracteres) y solo en `JOB`: con `SERVICE` es `400` `CONTACT_EMAIL_NOT_ALLOWED`; un formato inválido es `400` `VALIDATION_FAILED` con `details` del campo |
| PATCH | `/offers/{offerId}` | Titular; si el `type` solicitado es `JOB`, además el rol `EMPLOYER` | Editar oferta propia; responde `200` con la oferta actualizada. Un `type` `JOB` sin el rol es `403` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` (cerrar la oferta no lo exige). Acepta `contactEmail` con las mismas reglas que al crear |
| GET | `/offers/{offerId}/contact` | Cuenta activa con teléfono verificado | Contacto del autor de una oferta `SERVICE` activa (cuyo autor tiene la cuenta activa): `200` con `data` `{ phone, whatsappUrl }` (`https://wa.me/<número en dígitos E.164 sin +>?text=<mensaje con el título de la oferta>`). Cada consulta entregada se registra (cuenta, oferta e instante) y cada cuenta puede obtener el contacto de hasta 30 ofertas distintas por ventana móvil de 24 horas (`APP_CONTACT_REVEAL_DAILY_LIMIT`); repetir una oferta ya revelada en la ventana no consume cupo. Errores: `401` `UNAUTHENTICATED`, `403` `VERIFIED_ACCOUNT_REQUIRED`, `404` `OFFER_NOT_FOUND` (inexistente, no activa o de autor no activo), `409` `OFFER_CONTACT_NOT_AVAILABLE` (oferta `JOB`: el contacto de la empresa sigue siendo por postulación) y `CANNOT_CONTACT_OWN_OFFER`, `429` `CONTACT_REVEAL_LIMIT`, `400` `INVALID_PARAMETER`. El teléfono y el enlace no van en `GET /offers` ni en `GET /offers/{offerId}` |
| POST | `/offers/{offerId}/close` | Titular | Cerrar oferta propia; responde `200` con la oferta cerrada y cierra en la misma operación sus postulaciones `SUBMITTED` e `IN_REVIEW` (ver [Postulaciones y contacto](#postulaciones-y-contacto)). Errores: `401` `UNAUTHENTICATED`, `404` `OFFER_NOT_FOUND` (ajena o inexistente), `409` `OFFER_STATE_INVALID` (solo se cierran las ofertas `ACTIVE`; no cambia nada) y `400` `INVALID_PARAMETER` |
| GET | `/offers/mine` | Cuenta activa | Consultar ofertas propias; paginado, de la más reciente a la más antigua. Cada oferta lleva `reportedForReview` (`true` mientras está en revisión por reportes) |
| GET | `/profiles?q=&experienceRanges=&skillTypes=&page=&size=&sort=` | Cuenta autenticada | Buscar perfiles laborales públicos; paginado; filtros por etiqueta en [Etiquetas del perfil laboral](#etiquetas-del-perfil-laboral). Cada elemento trae `fullName` recortado (primer nombre e inicial de la segunda palabra, p. ej. `Carlos M.`), `skills`, `experience`, `bio`, `experienceRange`, `skillTypes` y `updatedAt`; sin id, teléfono ni otro dato de contacto, que solo se comparte al postularse |
| GET, PUT | `/profiles/me` | Titular | Consultar y editar perfil laboral propio; el `PUT` exige `skillTypes` (de uno a tres) y acepta `experienceRange` opcional; `200` con el perfil, o con `data` `null` si la cuenta aún no tiene perfil |

La búsqueda pública de ofertas devuelve DTOs sin teléfono ni dirección. Los perfiles públicos tampoco muestran teléfono, documento ni dirección exacta.

## Postulaciones y contacto

| Método | Ruta | Acceso | Uso |
|---|---|---|---|
| POST | `/applications` | Postulante activo con teléfono verificado | Postularse a una oferta disponible; cuerpo `{ "offerId": 123 }`. Responde `201` con la postulación `{ id, offerId, offerTitle, status, appliedAt }`. Las reglas se evalúan en este orden y la primera que falla responde: cuenta activa con teléfono verificado (`403` `ACCOUNT_NOT_ELIGIBLE_TO_APPLY`), oferta existente (`404` `OFFER_NOT_FOUND`), oferta activa (`409` `OFFER_NOT_AVAILABLE`), oferta propia (`409` `CANNOT_APPLY_TO_OWN_OFFER`), **cuenta de empresa** (`403` `EMPLOYER_CANNOT_APPLY`, cuenta con el rol `EMPLOYER`, leído de la cuenta y no del token) y postulación duplicada en cualquier estado (`409` `ALREADY_APPLIED`). Una postulación hecha antes de verificar la empresa se conserva |
| GET | `/applications/mine` | Titular | Historial de postulaciones; paginado, de la más reciente a la más antigua (orden por defecto `appliedAt` descendente con `id` de desempate; `sort` admite `appliedAt` e `id`). Mismo objeto que devuelve `POST /applications`. Filtro opcional `offerId`: devuelve solo la postulación de la persona a esa oferta (página con 0 o 1 elementos; el orden y la lista blanca no cambian). Errores: `401` `UNAUTHENTICATED`, `400` `INVALID_PARAMETER` con `offerId` no numérico o menor que 1 |
| GET | `/offers/{offerId}/applications` | Empresa titular de la oferta | Ver postulantes, sin sus teléfonos; paginado, de la más reciente a la más antigua. Cada postulación lleva `applicantId` (id numérico de la cuenta postulante, para reportarla). Una cuenta que no es titular recibe `404` `OFFER_NOT_FOUND` |
| PATCH | `/applications/{applicationId}/status` | Empresa titular | Actualizar estado del proceso; responde `200` con la postulación `{ id, offerId, offerTitle, applicantId, applicantName, status, appliedAt, contactAvailable }`. Transiciones admitidas: `SUBMITTED` a `IN_REVIEW`, `ACCEPTED` o `REJECTED`, e `IN_REVIEW` a `ACCEPTED` o `REJECTED`; cualquier otra, incluido pedir `CLOSED` o cambiar una postulación `CLOSED`, es `409` `APPLICATION_STATUS_INVALID` |
| GET | `/applications/{applicationId}/contact` | Empresa verificada titular | Revelar el teléfono y el enlace de WhatsApp solo para esa postulación; `200` con `data` `{ phone, whatsappUrl }` (`https://wa.me/<número en dígitos E.164 sin +>?text=<mensaje con el título de la oferta>`). Errores: `401`, `403` `VERIFIED_COMPANY_REQUIRED`, `404` `APPLICATION_NOT_FOUND`, `400` `INVALID_PARAMETER` |

El servidor vuelve a comprobar la empresa verificada, titularidad y postulación al revelar el contacto. El cliente no puede otorgarse acceso usando el indicador `contactAvailable`.

**Estados de la postulación:** `SUBMITTED`, `IN_REVIEW`, `ACCEPTED`, `REJECTED`, `WITHDRAWN` y `CLOSED`. `CLOSED` («Oferta cerrada») lo asigna solo el sistema: cuando una oferta pasa a `CLOSED`, sea porque su autor la cierra con `POST /offers/{offerId}/close` o porque la moderación aplica la acción `CLOSE` (`PATCH /admin/offers/{id}/moderation`), sus postulaciones `SUBMITTED` e `IN_REVIEW` pasan a `CLOSED` en la misma operación. Las `ACCEPTED`, `REJECTED` y `WITHDRAWN` conservan su estado, y si el cierre de la oferta se rechaza (`409` `OFFER_STATE_INVALID`) ninguna postulación cambia. `GET /applications/mine` y `GET /offers/{offerId}/applications` devuelven `CLOSED` como cualquier otro estado, y la empresa verificada titular sigue pudiendo consultar el contacto de una postulación `CLOSED`.

## Reportes y moderación

| Método | Ruta | Acceso | Uso |
|---|---|---|---|
| POST | `/reports` | Cuenta activa verificada | Reportar objetivo `OFFER` o `USER`; responde `201` con el reporte. Un reporte que lleva una oferta `ACTIVE` al umbral la envía a revisión (ver [Oferta enviada a revisión por reportes](#oferta-enviada-a-revisión-por-reportes)) |
| GET | `/admin/reports/queue` | Moderador o administrador | Cola agrupada por objetivo, `{ targetType, targetId, reportCount, reviewRequired }`; paginado, con orden fijo (el objetivo que más lleva esperando primero), sin `sort` |
| GET | `/admin/reports` | Moderador o administrador | Reportes abiertos individuales; paginado, del más antiguo al más reciente. Cada reporte lleva `target`, el resumen de su objetivo (ver [Resumen del objetivo](#resumen-del-objetivo-y-contacto-de-un-reporte)) |
| GET | `/admin/reports/{id}/contact` | Moderador o administrador | Teléfono y enlace de WhatsApp de la cuenta del reporte; cada apertura queda en el historial. Errores: `401`, `403` `ACCESS_DENIED`, `404` `REPORT_NOT_FOUND`, `REPORTED_OFFER_NOT_FOUND` o `REPORTED_USER_NOT_FOUND` |
| PATCH | `/admin/reports/{id}/resolution` | Moderador o administrador | Cuerpo `{ "decision": "RESOLVE" o "DISMISS", "reason": "...", "action": opcional, "suspendedUntil": opcional }`. Responde `200` con el reporte actualizado. Con `action` actúa también sobre el objetivo en el mismo paso (ver [Resolver con acción](#resolver-un-reporte-con-acción-sobre-el-objetivo)) |
| GET | `/admin/offers?status=` | Moderador o administrador | Ofertas de un estado (`PENDING_REVIEW`, `ACTIVE`, `INACTIVE`, `REJECTED`, `WITHDRAWN`, `HIDDEN` o `CLOSED`); sin `status` es la cola de `PENDING_REVIEW`. Paginado, de la más antigua a la más reciente (`sort=createdAt,desc` invierte el orden); cada elemento es la oferta como la ve su titular. Errores: `401`, `403` `ACCESS_DENIED`, `400` `INVALID_PARAMETER` (estado, orden o paginación inválidos). Reemplaza a `GET /admin/offers/pending`, que se retiró |
| PATCH | `/admin/offers/{id}/review` | Moderador o administrador | Aprobar o rechazar con motivo; responde `200` con la oferta actualizada |
| PATCH | `/admin/offers/{id}/moderation?action=APPROVE\|REJECT\|HIDE\|RESTORE\|CLOSE` | Moderador o administrador | Aprobar, rechazar, ocultar, restaurar o cerrar con motivo obligatorio (`400` `VALIDATION_FAILED` sin él). Responde `200` con la oferta actualizada; una acción desconocida es `400` `INVALID_PARAMETER`, una que el estado no admite es `409` `OFFER_STATE_INVALID` y una oferta inexistente es `404` `OFFER_NOT_FOUND`. `APPROVE` y `REJECT` solo desde `PENDING_REVIEW`; `HIDE` y `CLOSE` desde cualquier estado salvo `CLOSED` y `WITHDRAWN`; `RESTORE` solo desde `HIDDEN` o `REJECTED`. `CLOSE` cierra también las postulaciones abiertas. Cada acción queda en el historial y avisa al autor |
| POST | `/appeals` | Titular, incluso con cuenta suspendida | Apelar suspensión propia o decisión sobre oferta propia; responde `201` con la apelación |
| GET | `/admin/appeals/queue` | Moderador o administrador | Apelaciones pendientes; paginado, de la más antigua a la más reciente |
| PATCH | `/admin/appeals/{id}/resolution` | Moderador o administrador | Resolver apelación con decisión y motivo; responde `200` con la apelación actualizada |
| GET | `/notifications/mine` | Titular | Avisos de moderación propios; paginado, del más reciente al más antiguo. Cada aviso trae `readAt` (nulo si no se ha leído) |
| GET | `/notifications/mine/unread-count` | Titular | Cuántos avisos propios siguen sin leer: `200` con `data` `{ count }`. Errores: `401` `UNAUTHENTICATED` |
| PATCH | `/notifications/{id}/read` | Titular | Marca un aviso propio como leído; responde `200` con el aviso (mismo objeto que el listado). Idempotente: repetirlo conserva la fecha de lectura original. Errores: `401` `UNAUTHENTICATED`, `404` `NOTICE_NOT_FOUND` (inexistente o de otra persona), `400` `INVALID_PARAMETER` (id no numérico) |
| PATCH | `/notifications/mine/read` | Titular | Marca como leídos todos los avisos propios sin leer, en una sola sentencia; responde `200` con `data` nulo, también si no había ninguno. Errores: `401` `UNAUTHENTICATED` |
| GET | `/admin/actions` | Moderador o administrador | Historial auditable; paginado, del más reciente al más antiguo |

### Oferta enviada a revisión por reportes

Cuando las personas distintas con un reporte **abierto** sobre una oferta `ACTIVE` llegan al umbral (`APP_MODERATION_OFFER_REPORT_THRESHOLD`, por defecto `3`), la oferta pasa a `PENDING_REVIEW`, deja de ser pública (`GET /offers/{offerId}` responde `404` `OFFER_NOT_FOUND`; `POST /applications` responde `409` `OFFER_NOT_AVAILABLE`) y aparece en la cola de `GET /admin/offers`. Una oferta que no está `ACTIVE` no cambia de estado. El historial registra la acción `SENT_TO_REVIEW` con actor `SYSTEM`, y el autor recibe un aviso con el número de reportes, sin identidades ni explicaciones.

Las respuestas de ofertas que ven el autor y los moderadores incluyen `reportedForReview` (booleano): `true` mientras la oferta está en revisión por reportes. Cualquier decisión de moderación sobre la oferta lo vuelve `false`. `GET /admin/reports/queue` marca `reviewRequired` con el mismo umbral.

### Cascada de los reportes al decidir sobre una oferta

Cuando un moderador decide sobre una oferta, sus reportes **abiertos** se resuelven en la misma operación con el mismo motivo, sea cual sea la vía: `PATCH /admin/offers/{id}/moderation`, `PATCH /admin/offers/{id}/review` o resolver un reporte con `action`.

| Decisión sobre la oferta | Los reportes abiertos pasan a | Motivo |
|---|---|---|
| `REJECT`, `HIDE` | `RESOLVED` (válidos: cuentan para la reincidencia) | El de la decisión |
| `APPROVE`, `RESTORE` | `DISMISSED` | El de la decisión |
| `CLOSE` | `DISMISSED` | «La oferta se cerró. » y el de la decisión |

Cada reporte queda en el historial (`REPORT` con `RESOLVE` o `DISMISS`) y quien lo envió recibe su aviso. Si la decisión no puede aplicarse (`409` `OFFER_STATE_INVALID`) ningún reporte cambia. Descartar un reporte sin `action` no decide sobre la oferta y no cascada. Cerrar la oferta su propio autor (`POST /offers/{offerId}/close`) tampoco la activa.

### Resumen del objetivo y contacto de un reporte

Cada reporte de `GET /admin/reports` (y el que devuelve `PATCH /admin/reports/{id}/resolution`) incluye `target`, para que quien modera pueda verificar sin buscar el objetivo a mano:

| Campo | Contenido |
|---|---|
| `title` | Título de la oferta; `null` en un reporte de cuenta |
| `offerStatus` | Estado de la oferta (`ACTIVE`, `HIDDEN`…); `null` en un reporte de cuenta |
| `accountId`, `accountName`, `accountStatus` | La cuenta contactable: el autor de la oferta o la cuenta reportada |

`target` no incluye teléfono ni datos de quien reportó (los reportantes nunca se exponen). Se arma con una consulta de ofertas y una de cuentas por página, no una por reporte.

`GET /admin/reports/{id}/contact` responde `200` con `{ accountId, accountName, phone, whatsappUrl }` de esa cuenta y guarda en el historial de moderación (`GET /admin/actions`) la acción `CONTACT_OPENED` sobre la cuenta contactada: quién la abrió (`actorId`), cuándo (`createdAt`) y desde qué reporte (`reason`, por ejemplo «Reporte #5 sobre la oferta #27»). Cada apertura es un registro, aunque se repita, y la cuenta contactada no recibe ningún aviso. Es un `GET` con efecto de auditoría, como `GET /offers/{offerId}/contact`.

> **Limitación conocida.** `GET /admin/offers` devuelve `authorPhone` y `GET /admin/accounts` devuelve `phone`, así que el registro solo cubre los contactos abiertos desde un reporte. Quitar esos campos para que este endpoint sea la única vía está anotado en `docs/TODO.md`.

### Resolver un reporte con acción sobre el objetivo

`PATCH /admin/reports/{id}/resolution` acepta dos campos opcionales para resolver y actuar en un solo paso, con un único `reason` que usan el reporte, la acción y los avisos:

| `action` | Vale para | Efecto |
|---|---|---|
| `HIDE` | Reporte de oferta | Oculta la oferta (`HIDDEN`) |
| `CLOSE` | Reporte de oferta | Cierra la oferta y sus postulaciones abiertas, como un cierre de moderación |
| `REJECT` | Reporte de oferta | Rechaza la oferta; solo desde `PENDING_REVIEW` |
| `SUSPEND` | Reporte de cuenta | Suspende la cuenta, con `suspendedUntil` (fecha futura) o permanente si es nulo, y revoca sus sesiones |

- **Todo o nada.** Si la acción falla, el reporte sigue `OPEN` y no se registra ni avisa nada. Errores de la acción: `409` `OFFER_STATE_INVALID` (el estado de la oferta no la admite), `403` `ADMIN_SUSPENSION_FORBIDDEN` y `409` `LAST_ACTIVE_ADMIN` (protección de cuentas administradoras), `400` `SUSPENSION_END_INVALID` (fecha pasada) y `404` si el objetivo no existe.
- **Combinaciones inválidas** son `400` `REPORT_ACTION_NOT_ALLOWED`: una `action` con `DISMISS`, `SUSPEND` sobre un reporte de oferta, una acción de oferta sobre un reporte de cuenta, o `suspendedUntil` sin `SUSPEND`. Una `action` que no existe es `400` `MALFORMED_REQUEST`.
- **Avisos.** El reportante recibe el aviso de la resolución y, si hubo acción, el autor de la oferta o la cuenta suspendida recibe el de la acción, ambos con el mismo motivo.
- **Reportes de una oferta.** Una acción sobre una oferta resuelve también sus demás reportes abiertos (ver [Cascada de los reportes](#cascada-de-los-reportes-al-decidir-sobre-una-oferta)). Sobre una cuenta (`SUSPEND`) solo se resuelve ese reporte: los demás siguen abiertos y su `target` muestra el estado actual.

### Categorías de `POST /reports`

La categoría debe corresponder al tipo de objetivo:

| Objetivo | Categorías (rótulo) |
|---|---|
| `OFFER` | `SUSPICIOUS_OFFER` (oferta sospechosa), `FALSE_INFORMATION` (información falsa), `INAPPROPRIATE_CONTENT` (contenido inapropiado), `SCAM` (posible estafa), `SPAM`, `ILLEGAL` (contenido prohibido), `PRIVACY` (datos personales), `OTHER` (otro) |
| `USER` | `IMPERSONATION` (suplantación), `HARASSMENT` (acoso), `SUSPICIOUS_BEHAVIOR` (comportamiento sospechoso), `SCAM_ATTEMPT` (intento de estafa), `PRIVACY` (datos personales), `OTHER` (otro) |

Una categoría de otro objetivo es `400` `REPORT_CATEGORY_NOT_ALLOWED`, y `OTHER` sin explicación (ausente o en blanco) es `400` `REPORT_EXPLANATION_REQUIRED`; ambos llevan `details` con `{ field, code, msg }` del campo (`category` o `explanation`) y se validan antes de buscar el objetivo. Un valor que no existe (por ejemplo `FRAUD`, retirada en la migración `V9`) es `400` `MALFORMED_REQUEST`. En las demás categorías la explicación es opcional (máximo 1000 caracteres).

En todas las respuestas de moderación `targetId` es un número, `targetType` es uno de `USER`, `OFFER`, `REPORT` o `APPEAL` (los reportes solo admiten `USER` y `OFFER`), el `status` de una apelación es `OPEN`, `ACCEPTED` o `REJECTED`, y `actorId` es texto porque puede ser el identificador de una cuenta o `SYSTEM`/`SYSTEM_BOOTSTRAP`. Los avisos, las apelaciones y el historial usan los mismos nombres de campo para el mismo concepto.

Los reportantes no se exponen a las personas reportadas. La decisión y el motivo se comunican al afectado mediante notificaciones.

## Administración

| Método | Ruta | Acceso | Uso |
|---|---|---|---|
| GET | `/admin/accounts` | Moderador o administrador | Listar cuentas y su estado; paginado, con `roles` como lista de textos y `warningCount` (cuántas advertencias tiene la cuenta, contadas desde las acciones `WARN` de su historial y sin otra fuente; 0 si nunca fue advertida). Orden por defecto `id` ascendente; `sort` admite `createdAt` e `id`. Errores: `401` `UNAUTHENTICATED`, `403` `ACCESS_DENIED`, `400` `INVALID_PARAMETER` (`sort` o paginación inválidos) |
| PATCH | `/admin/accounts/{id}/suspension` | Moderador o administrador | Suspensión temporal (`suspendedUntil`) o permanente (`null`), con motivo. Responde `200` con la cuenta, con `warningCount`. Ver [protección de cuentas administradoras](#protección-de-cuentas-administradoras) |
| PATCH | `/admin/accounts/{id}/restore` | Moderador o administrador | Restaurar cuenta con motivo. Responde `200` con la cuenta actualizada (el mismo objeto del listado, con `warningCount`) |
| POST | `/admin/accounts/{id}/warnings` | Moderador o administrador | Advertir a una cuenta. Cuerpo `{ "reason": "..." }` (obligatorio, hasta 1000 caracteres). En una sola transacción registra la acción `WARN` sobre `USER` en el historial y avisa a la persona con un aviso `USER` / `WARN` y el motivo; no cambia el estado de la cuenta ni cierra sus sesiones. Responde `201` con la acción registrada `{ id, actorId, targetType, targetId, action, reason, createdAt }` (el mismo objeto de `GET /admin/actions`). Una cuenta puede recibir varias advertencias y una suspendida también. Errores: `401` `UNAUTHENTICATED`, `403` `ACCESS_DENIED`, `403` `ADMIN_WARNING_FORBIDDEN` (el destino es administrador y quien actúa no), `404` `ACCOUNT_NOT_FOUND`, `400` `VALIDATION_FAILED` (motivo ausente, en blanco o de más de 1000 caracteres) y `400` `INVALID_PARAMETER` (identificador no numérico). Ver [protección de cuentas administradoras](#protección-de-cuentas-administradoras) |
| GET | `/admin/company-verifications/pending` | Moderador o administrador | Solicitudes de verificación de empresa pendientes; paginado, de la más antigua a la más reciente. Cada solicitud incluye `requesterName` (nombre del solicitante) y nunca su teléfono |
| PATCH | `/admin/company-verifications/{verificationId}` | Moderador o administrador | Cuerpo `{ "approved": true\|false, "reason": "..." }`; aprobar otorga el rol `EMPLOYER`. Responde `200` con la solicitud actualizada |
| GET | `/admin/company-verifications?status=` | Moderador o administrador | Verificaciones de un estado (`PENDING` por defecto, `VERIFIED`, `REJECTED` o `REVOKED`, sin distinguir mayúsculas); paginado, de la más antigua a la más reciente. Mismo objeto que `/pending`, sin teléfonos. Errores: `401`, `403` `ACCESS_DENIED`, `400` `INVALID_PARAMETER` (estado desconocido, `sort` o paginación inválidos) |
| PATCH | `/admin/company-verifications/{verificationId}/revocation` | Moderador o administrador | Revoca una verificación `VERIFIED`. Cuerpo `{ "reason": "..." }` (obligatorio, hasta 500 caracteres). En una sola transacción: la verificación pasa a `REVOKED` (con el motivo en `reviewReason` y quién y cuándo en `reviewedBy` y `reviewedAt`), la cuenta pierde el rol `EMPLOYER`, sus ofertas `JOB` en `ACTIVE` pasan a `INACTIVE` con el motivo, y se registran el aviso a la empresa (`USER` / `COMPANY_VERIFICATION_REVOKED`) y las acciones `COMPANY_VERIFICATION_REVOKED` (sobre la cuenta) e `INACTIVATED` (una por oferta) en el historial. Responde `200` con la solicitud actualizada. Errores: `401`, `403` `ACCESS_DENIED`, `404` `VERIFICATION_REQUEST_NOT_FOUND`, `409` `VERIFICATION_NOT_REVOCABLE`, `400` `VALIDATION_FAILED` (motivo vacío) o `INVALID_PARAMETER`. La empresa vuelve a solicitar con `POST /me/company-verification` y recupera sus ofertas guardándolas de nuevo (vuelven a `PENDING_REVIEW`) |
| GET, POST | `/admin/categories` | Administrador | Listar (paginado por nombre) o crear categorías; crear responde `201` con la categoría |
| PATCH | `/admin/categories/{id}` | Administrador | Renombrar categoría |
| PATCH | `/admin/categories/{id}/deactivate` | Administrador | Desactivar sin borrar referencias históricas; responde `200` con la categoría (`active` en `false`) |

### Protección de cuentas administradoras

`PATCH /admin/accounts/{id}/suspension` aplica estas reglas cuando la cuenta destino tiene el rol `ADMIN`. El rol de quien actúa se lee de la base de datos, no del token:

| Situación | Respuesta |
|---|---|
| Quien actúa no es administrador (por ejemplo, un moderador) | `403` — la cuenta no cambia y sus sesiones no se revocan |
| El destino es la única cuenta administradora activa | `409` — la cuenta sigue activa |
| Un administrador suspende a otro y queda al menos un administrador activo | Se aplica como en cualquier otra cuenta |

`POST /admin/accounts/{id}/warnings` aplica solo la primera regla: una cuenta `ADMIN` la advierte únicamente un administrador (`403` `ADMIN_WARNING_FORBIDDEN`, con el rol de quien actúa leído de la base de datos). Advertir no quita acceso, así que no hay regla de la última cuenta administradora activa y un administrador puede advertir incluso a la única activa.

Dos administradores que se suspendan a la vez siendo los únicos activos se serializan: como máximo una suspensión se aplica. La suspensión permanente automática por reincidencia (cinco reportes válidos tras una suspensión temporal) **no se aplica** a cuentas administradoras; sus reportes quedan abiertos para revisión manual.

Estas reglas no cubren el acceso del operador a la base de datos: el alta, la recuperación y el bloqueo de administradores se hacen con `ops/sql/bootstrap-admin.sql` (ver `docs/ops-admin-recovery.md`).

Los endpoints `/admin/**` requieren un rol administrativo en el servidor. El guard del frontend mejora la navegación, pero no reemplaza esta autorización.

## Respuestas

Toda respuesta de la API, de éxito o de error, usa el mismo sobre JSON con `Content-Type: application/json;charset=UTF-8`. Los seis campos están siempre presentes; solo cambia su contenido:

```json
{
  "data": { "id": 7, "title": "Auxiliar de bodega" },
  "code": "OK",
  "msg": "Operación exitosa.",
  "details": [],
  "timestamp": "2026-11-18T15:04:05.123Z",
  "path": "/api/offers/7"
}
```

| Campo | Descripción |
|---|---|
| `data` | El recurso, una página de recursos (ver abajo) o `null` si la acción no devuelve nada. Un `data` ausente sale como `null`, no se omite. |
| `code` | `OK` en todo éxito. En un error, el código del catálogo de [Errores](#errores). |
| `msg` | Texto descriptivo en español. En un éxito es informativo: el cliente no debe depender de él ni mostrarlo como copy propio. |
| `details` | Lista vacía en todo éxito. En un error de validación trae un elemento por campo inválido. |
| `timestamp` | Instante de la respuesta en ISO-8601 UTC, truncado a milisegundos (la fracción se omite cuando es cero). |
| `path` | Ruta solicitada. |

**El estado vive solo en la cabecera HTTP.** El cuerpo no incluye `status`, `statusCode` ni `error`; el cliente decide por el estado de la cabecera y, en un error, por `code`.

| Situación | Estado | `data` |
|---|---|---|
| Consultar un recurso | `200` | el recurso |
| Consultar una colección | `200` | `{ "content": [...], "page": { "size", "number", "totalElements", "totalPages" } }` |
| Crear un recurso (`POST`) | `201` | el recurso creado |
| Cambiar un recurso existente | `200` | el mismo objeto que devuelve su consulta, ya actualizado |
| Acción que no afecta a un recurso (`logout`, verificaciones, recuperación) | `200` | `null` |
| Acción que emite un resultado sin crear un recurso (`login`, `refresh`) | `200` | el resultado (el par de tokens) |

No existe el `204`, un cuerpo vacío ni un objeto `{ "message": ... }` como respuesta de éxito.

**Toda colección está paginada**, sin excepción, incluido el catálogo de categorías (pide `size=100` para traerlo completo). Una colección vacía es `200` con `content: []` y `totalElements: 0`, nunca `404`. El cuerpo de la página solo contiene `content` y `page`; no expone campos internos de Spring. Los parámetros y el orden válidos están en [Paginación y orden](#paginación-y-orden).

## Errores

Todo error de la API —de un controlador, de validación, de la capa de seguridad o inesperado— usa el mismo sobre de [Respuestas](#respuestas), con `data` en `null`, y `Content-Type: application/json;charset=UTF-8`:

```json
{
  "data": null,
  "code": "PHONE_ALREADY_REGISTERED",
  "msg": "Ese teléfono ya está registrado.",
  "details": [],
  "timestamp": "2026-11-14T15:20:31.482Z",
  "path": "/api/auth/register"
}
```

El estado HTTP (en este ejemplo, `409`) viaja solo en la cabecera; el cuerpo no incluye `status` ni `error`.

| Campo | Descripción |
|---|---|
| `data` | Siempre `null` en un error. |
| `code` | Identificador estable en MAYÚSCULAS_CON_GUION_BAJO del catálogo de abajo. **Es lo que el cliente debe usar para decidir qué hacer**; un `code` no cambia ni se reutiliza. |
| `msg` | Texto legible en español, apto para mostrarse. No incluye datos sensibles ni texto de excepciones internas y puede cambiar sin aviso. |
| `details` | Lista de `{ "field", "code", "msg" }`. Solo trae elementos en los `400` de validación (`VALIDATION_FAILED`) y en parámetros inválidos (`INVALID_PARAMETER`); en el resto es una lista vacía, nunca se omite. |
| `timestamp` | Instante del error en ISO-8601 UTC, truncado a milisegundos (la fracción se omite cuando es cero). |
| `path` | Ruta solicitada. |

Ejemplo de validación (`POST /api/auth/register` con `{}`): `400`, `code` `VALIDATION_FAILED` y un elemento de `details` por campo, por ejemplo `{ "field": "phone", "code": "NOT_BLANK", "msg": "..." }`. El `code` de cada detalle es el nombre de la restricción incumplida (`NOT_BLANK`, `NOT_NULL`, `SIZE`, `PATTERN`, `ASSERT_TRUE`, …).

### Estados HTTP de error

| Estado | Cuándo |
|---|---|
| `400` | Entrada inválida: cuerpo ilegible o malformado, validación, parámetro o tipo inválido, orden o paginación desconocidos. **Nunca `500`.** |
| `401` | Sin sesión válida o credenciales incorrectas. |
| `403` | Sesión válida sin permiso para la acción. |
| `404` | El recurso o la ruta no existe. |
| `405`, `406`, `415` | Método, formato de respuesta o `Content-Type` no soportados. |
| `409` | La acción choca con el estado actual del recurso. |
| `429` | Límite de uso (por ejemplo, reenvío de códigos). |
| `500` | Solo fallos inesperados, siempre con `code` `INTERNAL_ERROR` y un mensaje genérico; el detalle queda en el registro del servidor. |

### Catálogo de códigos

Cada `code` que la API puede emitir. La prueba `ErrorCatalogDocTest` falla si esta tabla y el catálogo del backend (`ErrorCode`) dejan de coincidir.

**Genéricos**

| Código | Estado | Significado |
|---|---|---|
| `UNAUTHENTICATED` | 401 | Debes iniciar sesión para continuar. |
| `ACCESS_DENIED` | 403 | No tienes permiso para realizar esta acción. |
| `VALIDATION_FAILED` | 400 | Hay datos inválidos en la solicitud. |
| `MALFORMED_REQUEST` | 400 | No se pudo interpretar el cuerpo de la solicitud. |
| `INVALID_PARAMETER` | 400 | Un parámetro de la solicitud no es válido. |
| `RESOURCE_NOT_FOUND` | 404 | El recurso solicitado no existe. |
| `METHOD_NOT_ALLOWED` | 405 | El método HTTP no está permitido para este recurso. |
| `NOT_ACCEPTABLE` | 406 | El servidor no puede responder en el formato solicitado. |
| `UNSUPPORTED_MEDIA_TYPE` | 415 | El tipo de contenido de la solicitud no está soportado. |
| `INTERNAL_ERROR` | 500 | Ocurrió un error inesperado. Intenta de nuevo más tarde. |

**Cuentas y sesión**

| Código | Estado | Significado |
|---|---|---|
| `PHONE_ALREADY_REGISTERED` | 409 | Ese teléfono ya está registrado. |
| `INVALID_CREDENTIALS` | 401 | Teléfono o contraseña incorrectos. |
| `INVALID_REFRESH_TOKEN` | 401 | La sesión no es válida o ya venció. Inicia sesión de nuevo. |
| `VERIFICATION_CODE_INVALID` | 400 | El código de verificación es inválido o venció. |
| `VERIFICATION_RESEND_WAIT` | 429 | Espera un momento antes de pedir otro código. |
| `VERIFICATION_RESEND_LIMIT` | 429 | Alcanzaste el límite de reenvíos de código. Intenta más tarde. |
| `ACCOUNT_NOT_FOUND` | 404 | La cuenta no existe. |
| `VERIFIED_ACCOUNT_REQUIRED` | 403 | Se requiere una cuenta activa y verificada. |

**Verificación de empresa**

| Código | Estado | Significado |
|---|---|---|
| `VERIFICATION_REQUEST_NOT_FOUND` | 404 | La solicitud de verificación no existe. |
| `VERIFICATION_REQUEST_ACTIVE` | 409 | Ya tienes una solicitud de verificación activa. |
| `VERIFICATION_REQUEST_NOT_PENDING` | 409 | Solo se pueden revisar solicitudes pendientes. |
| `VERIFICATION_NOT_REVOCABLE` | 409 | Solo se puede revocar una verificación vigente. |
| `REJECTION_REASON_REQUIRED` | 400 | Indica el motivo del rechazo. |

**Ofertas y categorías**

| Código | Estado | Significado |
|---|---|---|
| `OFFER_NOT_FOUND` | 404 | La oferta no existe. |
| `OFFER_NOT_EDITABLE` | 409 | La oferta ya no se puede editar. |
| `OFFER_STATE_INVALID` | 409 | El estado actual de la oferta no permite esta acción. |
| `ACCOUNT_NOT_ELIGIBLE_TO_PUBLISH` | 403 | Necesitas una cuenta activa, con teléfono verificado y términos aceptados para publicar. |
| `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` | 403 | Para publicar ofertas de empleo verifica tu empresa con NIT o RUT. |
| `CONTACT_EMAIL_NOT_ALLOWED` | 400 | El correo empresarial solo se admite en las ofertas de empleo. |
| `OFFER_CONTACT_NOT_AVAILABLE` | 409 | El contacto solo está disponible en las ofertas de servicio; para un empleo, postúlate. |
| `CANNOT_CONTACT_OWN_OFFER` | 409 | No puedes consultar el contacto de tu propia oferta. |
| `CONTACT_REVEAL_LIMIT` | 429 | Alcanzaste el límite diario de contactos consultados. Intenta de nuevo más tarde. |
| `SALARY_RANGE_INVALID` | 400 | El salario mínimo no puede superar al máximo. |
| `CATEGORY_NOT_FOUND` | 404 | La categoría no existe. |
| `CATEGORY_ALREADY_EXISTS` | 409 | Ya existe una categoría con ese nombre. |
| `CATEGORY_UNAVAILABLE` | 400 | La categoría no está disponible. |

**Postulaciones**

| Código | Estado | Significado |
|---|---|---|
| `APPLICATION_NOT_FOUND` | 404 | La postulación no existe. |
| `ALREADY_APPLIED` | 409 | Ya te postulaste a esta oferta. |
| `CANNOT_APPLY_TO_OWN_OFFER` | 409 | No puedes postularte a tu propia oferta. |
| `OFFER_NOT_AVAILABLE` | 409 | La oferta no está disponible para postulaciones. |
| `EMPLOYER_CANNOT_APPLY` | 403 | Una cuenta de empresa no puede postularse a ofertas. |
| `ACCOUNT_NOT_ELIGIBLE_TO_APPLY` | 403 | Necesitas una cuenta activa con teléfono verificado para postularte. |
| `VERIFIED_COMPANY_REQUIRED` | 403 | Necesitas una cuenta de empresa verificada vigente para ver el contacto del postulante. |
| `APPLICATION_STATUS_INVALID` | 409 | El estado de la postulación no permite este cambio. |

**Moderación**

| Código | Estado | Significado |
|---|---|---|
| `REPORT_NOT_FOUND` | 404 | El reporte no existe. |
| `REPORTED_USER_NOT_FOUND` | 404 | La persona reportada no existe. |
| `REPORTED_OFFER_NOT_FOUND` | 404 | La oferta reportada no existe. |
| `REPORT_NOT_OPEN` | 409 | Solo se pueden resolver o descartar reportes abiertos. |
| `REPORT_ALREADY_OPEN` | 409 | Ya tienes un reporte activo sobre este objetivo. |
| `CANNOT_REPORT_OWN_ACCOUNT` | 400 | No puedes reportar tu propia cuenta. |
| `REPORT_DECISION_INVALID` | 400 | La decisión debe ser RESOLVE o DISMISS. |
| `REPORT_ACTION_NOT_ALLOWED` | 400 | La acción no corresponde a la decisión ni al tipo de objetivo del reporte. |
| `REPORT_CATEGORY_NOT_ALLOWED` | 400 | La categoría no corresponde al tipo de objetivo reportado. |
| `REPORT_EXPLANATION_REQUIRED` | 400 | Explica el motivo del reporte cuando la categoría es «Otro». |
| `REASON_REQUIRED` | 400 | Indica el motivo. |
| `SUSPENSION_END_INVALID` | 400 | La fecha de fin de la suspensión debe ser futura. |
| `ADMIN_SUSPENSION_FORBIDDEN` | 403 | Solo un administrador puede suspender a otro administrador. |
| `ADMIN_WARNING_FORBIDDEN` | 403 | Solo un administrador puede advertir a otro administrador. |
| `LAST_ACTIVE_ADMIN` | 409 | No se puede suspender a la última cuenta administradora activa. |
| `NOTICE_NOT_FOUND` | 404 | El aviso no existe. |
| `APPEAL_NOT_FOUND` | 404 | La apelación no existe. |
| `APPEAL_NOT_ALLOWED` | 403 | No puedes apelar este objetivo. |
| `APPEAL_NOT_OPEN` | 409 | La apelación ya fue resuelta. |
| `APPEAL_ALREADY_OPEN` | 409 | Ya existe una apelación abierta. |
| `APPEAL_TARGET_INVALID` | 400 | Solo se puede apelar sobre una cuenta o una oferta. |
| `APPEAL_DECISION_INVALID` | 400 | La decisión debe ser ACCEPT o REJECT. |

## Etiquetas del perfil laboral

El perfil laboral guarda dos etiquetas estructuradas, enumeraciones cerradas del backend (el texto en español vive en el frontend, `core/profiles/profile-labels.ts`):

| Campo | Valores válidos |
|---|---|
| `experienceRange` (opcional, una opción) | `UNDER_1`, `ONE_TO_THREE`, `THREE_TO_FIVE`, `OVER_FIVE` |
| `skillTypes` (obligatorio, de uno a tres) | `FOOD_KITCHEN`, `CONSTRUCTION`, `CUSTOMER_SERVICE_SALES`, `TRANSPORT_DELIVERY`, `TECHNICAL_TRADES`, `CARE_HOME`, `ADMIN_ACCOUNTING`, `BEAUTY`, `SECURITY`, `EDUCATION`, `OTHER`, `NONE` |

- `PUT /profiles/me` exige `skillTypes`: ausente, nulo, vacío, con más de tres tipos distintos, o `NONE` («Sin habilidades destacadas») junto a otro tipo responde `400` `VALIDATION_FAILED` con `details[].field` igual a `skillTypes`. Los tipos repetidos se colapsan. Un valor fuera de las listas responde `400` `MALFORMED_REQUEST`. La respuesta y `GET /profiles/me` devuelven `experienceRange` (`null` si falta) y `skillTypes` (ordenados según la lista anterior).
- `GET /profiles` acepta `experienceRanges` y `skillTypes`, cada uno con varios valores separados por coma o con el parámetro repetido. Dentro de un filtro los valores se combinan con «o»; entre filtros y con `q`, con «y». Un valor vacío equivale a ausente; un valor desconocido responde `400` `INVALID_PARAMETER` con el parámetro en `details[0].field`.
- Los perfiles anteriores a las etiquetas quedan con `experienceRange` `null` y `skillTypes` `[]`: aparecen en la búsqueda sin filtros y por texto, pero un filtro de etiqueta los excluye hasta que su titular guarde el perfil con un tipo de habilidad.
- Añadir un valor exige cambiar el enum y su restricción `CHECK` en una migración nueva, y la lista del frontend.

## Paginación y orden

Toda colección es paginada y acepta `page` (entero ≥ 0, por defecto 0), `size` (entero ≥ 1, por defecto 20) y `sort=<propiedad>[,asc|desc]`. Un valor inválido responde `400` con `code` `INVALID_PARAMETER` y el parámetro en `details`; nunca `500`. Un `size` mayor a 100 no se rechaza: se recorta a 100.

| Listado | Propiedades válidas en `sort` |
|---|---|
| `GET /offers` | `createdAt`, `title`, `municipality` (se aplican después del orden por fecha de creación descendente) |
| `GET /profiles` | `updatedAt` (por defecto `updatedAt` descendente, con `id` como desempate) |
| `GET /admin/accounts` | `createdAt`, `id` (por defecto `id` ascendente) |
| `GET /categories`, `GET /admin/categories` | `name`, `id` (por defecto `name` ascendente) |
| `GET /offers/mine` | `createdAt`, `id` (por defecto `createdAt` descendente) |
| `GET /admin/offers` | `createdAt`, `updatedAt`, `id` (por defecto `createdAt` ascendente) |
| `GET /applications/mine`, `GET /offers/{offerId}/applications` | `appliedAt`, `id` (por defecto `appliedAt` descendente) |
| `GET /admin/reports`, `GET /admin/appeals/queue` | `createdAt`, `id` (por defecto `createdAt` ascendente) |
| `GET /admin/actions`, `GET /notifications/mine` | `createdAt`, `id` (por defecto `createdAt` descendente) |
| `GET /admin/reports/queue` | No admite `sort`: cualquier valor es `400` `INVALID_PARAMETER` |
| `GET /admin/company-verifications/pending`, `GET /admin/company-verifications` | `submittedAt`, `id` (por defecto `submittedAt` ascendente) |

Cualquier otra propiedad responde `400` con `code` `INVALID_PARAMETER` y `details[0].field` igual a `sort`.

## Configuración y seguridad

El perfil local (`local`) tiene valores de desarrollo para PostgreSQL y crea claves RSA en `.local-keys/` (ignoradas por Git). El resto de perfiles requiere `DB_USERNAME`, `DB_PASSWORD`, `JWT_PRIVATE_KEY_LOCATION` y `JWT_PUBLIC_KEY_LOCATION`. `CORS_ALLOWED_ORIGINS` acepta orígenes explícitos, separados por comas; no acepta `*`.

El esquema lo crean las migraciones de Flyway (`backend/src/main/resources/db/migration`) al arrancar; Hibernate solo lo valida (`JPA_DDL_AUTO=validate`, valor por defecto). No uses `update` ni `create`. Consulta [migraciones de base de datos](database-migrations.md) para agregar migraciones, desplegar sobre una base vacía o adoptar una existente. No reutilices las credenciales de ejemplo ni las claves locales en producción.

## Ejecución local

1. Instala Docker Desktop y confirma que Docker Engine está iniciado.
2. Opcionalmente copia `.env.example` a `.env` y configura credenciales locales.
3. En la raíz, ejecuta `docker compose up --build`.
4. Abre `http://localhost:4200`; la aplicación usa el proxy `/api` de Nginx. La API directa responde en `http://localhost:8080/api/public/health`.
5. `docker compose down` apaga los servicios y conserva los datos. `docker compose up -d` vuelve a iniciarlos con los volúmenes existentes.

### Códigos de verificación en local

El backend no envía SMS todavía. El canal de entrega se elige con `app.verification.sender` (variable `APP_VERIFICATION_SENDER`); el único valor disponible es `log`, que escribe en el log del backend, a nivel `INFO`, una línea `VERIFICATION_CODE phone=<teléfono> code=<código>`. El perfil `local` lo selecciona en `application-local.properties`, así que en desarrollo no hace falta configurar nada. Con Docker Compose:

```powershell
docker compose logs backend | Select-String "VERIFICATION_CODE"
```

Fuera del perfil `local` la variable es obligatoria; sin ella el backend no inicia. El procedimiento para entregar los códigos a mano en un despliegue está en [deploy-render.md](deploy-render.md).

### Cuenta administradora local

**Solo para el perfil `local`.** No existe aún un mecanismo de alta del primer administrador en producción; se define en el change `bootstrap-platform-admin`.

1. Registra una cuenta y verifica su teléfono (desde `http://localhost:4200/register` o con `POST /auth/register` y `POST /auth/verify-phone`).
2. Promuévela a `ADMIN` con el teléfono exactamente como se registró:

   ```powershell
   docker compose exec db psql -U postgres -d bolsa_trabajo -c "INSERT INTO account_roles (account_id, role) SELECT id, 'ADMIN' FROM user_accounts u WHERE u.phone = '+573001234567' AND u.phone_verified AND u.status = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM account_roles r WHERE r.account_id = u.id AND r.role = 'ADMIN');"
   ```

   Usa `'MODERATOR'` en lugar de `'ADMIN'` para crear un moderador. Si cambiaste `DB_USERNAME` o `DB_NAME` en `.env`, ajusta `-U` y `-d`. La salida `INSERT 0 1` confirma el cambio; `INSERT 0 0` indica que el teléfono no existe, no está verificado o ya era administrador.
3. Inicia sesión de nuevo o renueva la sesión con `POST /auth/refresh`: los roles viajan en el access token y solo se actualizan al emitir uno nuevo.

### Prueba de extremo a extremo de la API

`scripts/e2e-api.ps1` recorre contra el stack local los flujos de registro, verificación, publicación, moderación, verificación de empresa, postulación, revelación de contacto, reportes, suspensión, apelación y cierre de sesión, con casos permitidos y denegados. Crea cuentas nuevas en cada ejecución (no modifica datos existentes) y aplica el procedimiento de cuenta administradora local descrito arriba.

```powershell
docker compose up -d --build
.\scripts\e2e-api.ps1                     # flujos de la API
.\scripts\e2e-api.ps1 -VerifyPersistence  # además reinicia el stack y comprueba que los datos se conservan
```

Termina con código `0` si todas las comprobaciones pasan. Si cambiaste `DB_USERNAME` o `DB_NAME`, usa `-DbUser` y `-DbName`.

Para ejecutar las aplicaciones con herramientas locales, consulta [backend/README.md](../backend/README.md) y [frontend/README.md](../frontend/README.md). Las pruebas se ejecutan con `backend/mvnw.cmd test` y `cd frontend; npm test -- --watch=false --browsers=ChromeHeadless`.
