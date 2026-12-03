# moderation Specification

## Purpose

Proporciona herramientas y trazabilidad para revisar publicaciones y reportes, proteger a la comunidad y administrar las cuentas y categorías de la plataforma.

## Requirements

### Requirement: Revisión de publicaciones
El sistema SHALL permitir que moderadores revisen, aprueben, rechacen, oculten, restauren y cierren publicaciones, registrando el motivo y la decisión.

#### Scenario: Aprobación de publicación
- **WHEN** un moderador aprueba una publicación pendiente
- **THEN** el sistema registra quién y cuándo aprobó, y la hace visible si no existe otra restricción

#### Scenario: Rechazo con motivo
- **WHEN** un moderador rechaza una publicación
- **THEN** el sistema registra el motivo y lo comunica al autor

### Requirement: Revisión preventiva
El sistema SHALL someter a revisión previa las publicaciones nuevas y las publicaciones activas o inactivas que su autor edite, y SHALL marcar para revisión las publicaciones que alcancen el umbral de reportes.

#### Scenario: Publicación nueva
- **WHEN** un autor habilitado crea una publicación
- **THEN** el sistema la deja pendiente de revisión y no la muestra públicamente hasta que sea aprobada

#### Scenario: Publicación editada
- **WHEN** el autor edita una publicación activa o inactiva
- **THEN** el sistema la devuelve a revisión pendiente

#### Scenario: Publicación marcada
- **WHEN** una publicación cumple un criterio de revisión
- **THEN** el sistema la coloca en una cola de revisión sin afirmar que el contenido sea fraudulento

### Requirement: Reporte de publicaciones y usuarios
El sistema SHALL permitir que usuarios autenticados reporten publicaciones o usuarios mediante una categoría válida para el tipo de objetivo y, cuando corresponda, una explicación.

#### Scenario: Reporte recibido
- **WHEN** un usuario envía un reporte válido
- **THEN** el sistema registra reportante, objetivo, categoría, fecha y explicación suministrada
- **AND** responde `201` con el sobre `ApiResponse` completo (`data` con el reporte, `code` `OK`, `msg`, `details` vacío, `timestamp` y `path`)

#### Scenario: Reporte duplicado
- **WHEN** un usuario intenta reportar repetidamente el mismo objetivo mientras su reporte previo sigue vigente
- **THEN** el sistema evita contar reportes duplicados de ese usuario como reportantes únicos
- **AND** responde `409` con `code` `REPORT_ALREADY_OPEN` y `data` nulo

### Requirement: Gestión y trazabilidad de reportes
El sistema SHALL permitir a moderadores consultar, resolver o descartar reportes y conservar el historial de cada decisión.

#### Scenario: Reporte resuelto
- **WHEN** un moderador resuelve o descarta un reporte
- **THEN** el sistema registra responsable, fecha, resultado y motivo

### Requirement: Umbral de revisión de publicaciones
El sistema SHALL enviar a revisión una publicación activa cuando alcance el umbral configurable de reportes abiertos de personas distintas (por defecto, tres), sin considerar los reportes ya resueltos o descartados.

#### Scenario: Se alcanza el umbral
- **WHEN** el número de personas distintas con un reporte abierto sobre una oferta `ACTIVE` llega al umbral
- **THEN** el sistema envía la oferta a revisión y la agrega a la cola de moderación, como se describe en «Envío a revisión por reportes»

#### Scenario: Por debajo del umbral
- **WHEN** una oferta `ACTIVE` tiene menos reportes abiertos que el umbral
- **THEN** la oferta sigue `ACTIVE` y pública

#### Scenario: Oferta que no está activa
- **WHEN** una oferta `HIDDEN`, `REJECTED`, `CLOSED`, `INACTIVE`, `WITHDRAWN` o ya `PENDING_REVIEW` alcanza el umbral
- **THEN** el sistema no cambia su estado ni vuelve a avisar al autor, y los reportes quedan abiertos

#### Scenario: Reportes descartados no cuentan
- **WHEN** una oferta tuvo reportes que un moderador resolvió o descartó
- **THEN** solo los reportes abiertos cuentan para el umbral

#### Scenario: Umbral configurable
- **WHEN** el valor de `APP_MODERATION_OFFER_REPORT_THRESHOLD` es 5
- **THEN** una oferta `ACTIVE` pasa a revisión con el quinto reporte abierto y no antes

### Requirement: Suspensión de cuentas
El sistema SHALL permitir a moderadores suspender temporal o permanentemente cuentas, bloquear su acceso y registrar la razón y duración cuando aplique. Las cuentas con rol de administrador SHALL estar protegidas: solo otro administrador puede suspenderlas, nunca la última cuenta administradora activa, y la suspensión automática por reincidencia no les aplica.

#### Scenario: Cuenta suspendida
- **WHEN** un moderador suspende una cuenta
- **THEN** el sistema impide iniciar o renovar sesiones y conserva la acción en el historial de moderación

#### Scenario: Reincidencia reportada
- **WHEN** una cuenta sin rol de administrador, previamente suspendida temporalmente, acumula cinco nuevos reportes válidos
- **THEN** el sistema aplica suspensión permanente, registra la causa y permite al titular apelar

#### Scenario: Moderador intenta suspender a un administrador
- **WHEN** una cuenta sin rol de administrador intenta suspender una cuenta con rol de administrador
- **THEN** el sistema deniega la acción y no cambia el estado ni las sesiones de la cuenta

#### Scenario: Administrador suspende a otro administrador
- **WHEN** un administrador suspende a otro administrador y queda al menos un administrador activo distinto de la cuenta suspendida
- **THEN** el sistema aplica la suspensión como en cualquier otra cuenta

#### Scenario: Último administrador activo
- **WHEN** se intenta suspender a la única cuenta administradora activa
- **THEN** el sistema rechaza la acción con un conflicto y la cuenta sigue activa

#### Scenario: Suspensiones simultáneas entre administradores
- **WHEN** dos administradores, únicos activos, intentan suspenderse mutuamente al mismo tiempo
- **THEN** como máximo una de las suspensiones se aplica y siempre queda un administrador activo

#### Scenario: Reincidencia en una cuenta administradora
- **WHEN** una cuenta con rol de administrador cumple la condición de reincidencia
- **THEN** el sistema no la suspende automáticamente y conserva los reportes para revisión manual

### Requirement: Apelación
El sistema SHALL permitir a una persona solicitar revisión de una suspensión de cuenta o publicación y adjuntar una explicación o evidencia.

#### Scenario: Apelación presentada
- **WHEN** una persona presenta una apelación válida
- **THEN** el sistema registra la solicitud para revisión sin reactivar automáticamente la cuenta o publicación

### Requirement: Transparencia de moderación
El sistema SHALL informar al afectado el motivo de rechazo de una publicación o suspensión de una cuenta, sin revelar datos privados de reportantes.

#### Scenario: Notificación de acción
- **WHEN** una acción de moderación afecta una publicación o cuenta
- **THEN** el sistema comunica al afectado la acción y su motivo

### Requirement: Administración de categorías
El sistema SHALL permitir a administradores crear, editar y desactivar categorías, conservando las referencias históricas de publicaciones existentes.

#### Scenario: Categoría desactivada
- **WHEN** un administrador desactiva una categoría
- **THEN** la categoría deja de estar disponible para nuevas publicaciones y permanece asociada a publicaciones existentes

### Requirement: Acceso administrativo
El sistema SHALL restringir funciones de moderación y administración a cuentas con permisos administrativos apropiados.

#### Scenario: Usuario sin permiso administrativo
- **WHEN** un usuario sin permiso intenta ejecutar una acción de moderación
- **THEN** el sistema deniega la operación y no modifica el recurso

### Requirement: Contenido prohibido y seguridad comunitaria
El sistema SHALL permitir retirar contenido de estafas, esquemas piramidales, solicitudes de dinero para empleo, explotación sexual, actividades ilegales, suplantación, spam, datos personales de terceros o riesgo evidente.

#### Scenario: Contenido prohibido detectado
- **WHEN** un moderador determina que una publicación infringe las reglas de contenido
- **THEN** puede ocultarla o retirarla y registrar la razón

### Requirement: Listado administrativo de ofertas por estado
El sistema SHALL ofrecer a moderadores y administradores `GET /admin/offers`, que lista las ofertas de cualquier estado, paginadas, filtradas por el parámetro `status` y, sin él, las pendientes de revisión.

#### Scenario: Cola por defecto
- **WHEN** un moderador envía `GET /admin/offers` sin `status`
- **THEN** responde 200 con el sobre `ApiResponse` completo y en `data.content` solo ofertas `PENDING_REVIEW`, de la más antigua a la más reciente con `id` como desempate, dentro de `{ content, page: { size, number, totalElements, totalPages } }`

#### Scenario: Filtro por estado
- **WHEN** un administrador envía `GET /admin/offers?status=ACTIVE`
- **THEN** responde 200 con el sobre `ApiResponse` completo y en `data.content` solo ofertas `ACTIVE`, con los mismos datos que ve su titular, incluidos el estado y el motivo de la última decisión

#### Scenario: Estado sin ofertas
- **WHEN** un moderador consulta un estado en el que no hay ofertas
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data.content` vacío

#### Scenario: Orden permitido
- **WHEN** un moderador envía `GET /admin/offers?status=ACTIVE&sort=createdAt,desc`
- **THEN** responde 200 con las ofertas de la más reciente a la más antigua; las propiedades ordenables son `createdAt`, `updatedAt` e `id`

#### Scenario: Estado desconocido
- **WHEN** un moderador envía `GET /admin/offers?status=ZZZ`
- **THEN** responde 400 con `code` `INVALID_PARAMETER`, `data` null y `details` con `{ field: "status", code, msg }`

#### Scenario: Orden o paginación inválidos
- **WHEN** un moderador envía `GET /admin/offers` con un `sort` fuera de la lista permitida o con `page` o `size` inválidos
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Listado sin sesión
- **WHEN** se envía `GET /admin/offers` sin sesión válida
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

#### Scenario: Listado sin permiso administrativo
- **WHEN** una cuenta sin rol `MODERATOR` ni `ADMIN` envía `GET /admin/offers`
- **THEN** responde 403 con `code` `ACCESS_DENIED` y `data` null

### Requirement: Acciones de moderación sobre ofertas según su estado
El sistema SHALL permitir a moderadores y administradores ocultar, restaurar y cerrar ofertas mediante `PATCH /admin/offers/{offerId}/moderation?action=` con un motivo obligatorio, y SHALL rechazar toda acción que el estado actual de la oferta no admita sin modificar nada.

#### Scenario: Ocultar una oferta activa
- **WHEN** un moderador envía `PATCH /admin/offers/{offerId}/moderation?action=HIDE` con un motivo sobre una oferta `ACTIVE`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con la oferta en `HIDDEN` y el motivo, la oferta deja de ser pública, y el historial de moderación registra al actor, la acción y el motivo

#### Scenario: Restaurar una oferta oculta o rechazada
- **WHEN** un moderador envía `PATCH /admin/offers/{offerId}/moderation?action=RESTORE` con un motivo sobre una oferta `HIDDEN` o `REJECTED`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con la oferta en `ACTIVE`, que vuelve a ser pública

#### Scenario: Cerrar una oferta activa u oculta
- **WHEN** un moderador envía `PATCH /admin/offers/{offerId}/moderation?action=CLOSE` con un motivo sobre una oferta `ACTIVE` u `HIDDEN`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con la oferta en `CLOSED`, y sus postulaciones abiertas pasan a `CLOSED` en la misma operación

#### Scenario: El autor recibe un aviso
- **WHEN** un moderador oculta, restaura o cierra una oferta
- **THEN** el autor recibe un aviso de moderación con la acción y el motivo

#### Scenario: Acción que el estado no admite
- **WHEN** un moderador envía una acción que el estado actual de la oferta no admite, por ejemplo `HIDE` sobre una oferta `CLOSED`, `RESTORE` sobre una `ACTIVE` o `APPROVE` sobre una que no está pendiente
- **THEN** responde 409 con `code` `OFFER_STATE_INVALID` y `data` null, y la oferta y sus postulaciones no cambian

#### Scenario: Motivo ausente
- **WHEN** un moderador envía la acción sin motivo o con un motivo vacío
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field: "reason", code, msg }`, y la oferta no cambia

#### Scenario: Acción desconocida
- **WHEN** un moderador envía `action=ZZZ`
- **THEN** responde 400 con `code` `INVALID_PARAMETER`, `data` null y `details` con `{ field: "action", code, msg }`

#### Scenario: Oferta inexistente
- **WHEN** un moderador envía una acción sobre una oferta que no existe
- **THEN** responde 404 con `code` `OFFER_NOT_FOUND` y `data` null

#### Scenario: Acción sin sesión o sin permiso
- **WHEN** se envía la acción sin sesión válida, o con una cuenta sin rol `MODERATOR` ni `ADMIN`
- **THEN** responde 401 con `code` `UNAUTHENTICATED` en el primer caso y 403 con `code` `ACCESS_DENIED` en el segundo, ambos con `data` null y sin modificar la oferta

### Requirement: Panel de moderación de ofertas
La pantalla de moderación de ofertas SHALL listar las ofertas de cualquier estado con un filtro por estado, mostrar por cada una solo las acciones que su estado admite y mostrar el contenido de la oferta para que el moderador pueda juzgarla. Cada acción SHALL ejecutarse en el diálogo de acción y su resultado SHALL informarse con un toast; la pantalla NO SHALL tener un formulario de motivo en la tarjeta ni un mensaje fijo de resultado.

#### Scenario: Vista inicial
- **WHEN** un moderador abre la pantalla de moderación de ofertas
- **THEN** ve las ofertas pendientes de revisión, con el filtro de estado en «Pendientes de revisión», y un mensaje cuando no hay ninguna

#### Scenario: Cambio de filtro
- **WHEN** el moderador elige otro estado en el filtro
- **THEN** la pantalla carga las ofertas de ese estado, conserva el contenido anterior mientras carga y muestra un estado de carga con texto contextual

#### Scenario: Acciones disponibles por estado
- **WHEN** la pantalla muestra una oferta
- **THEN** ofrece aprobar y rechazar si está `PENDING_REVIEW`; ocultar y cerrar si está `ACTIVE` o `INACTIVE`; restaurar y cerrar si está `HIDDEN`; restaurar si está `REJECTED`; y ninguna acción si está `CLOSED` o `WITHDRAWN`

#### Scenario: Contenido de la oferta
- **WHEN** el moderador abre el detalle de una oferta en la pantalla
- **THEN** ve su descripción, sus responsabilidades, el tipo, el autor y, si existe, el motivo de la última decisión

#### Scenario: Motivo y fecha de la decisión
- **WHEN** la pantalla muestra una oferta rechazada, oculta o cerrada
- **THEN** la tarjeta incluye un bloque destacado con la decisión y su fecha («Rechazada el …», «Ocultada el …» o «Cerrada el …», con la fecha de la última actualización de la oferta) y el motivo con su etiqueta propia: «Motivo del rechazo», «Motivo de la ocultación» o «Motivo del cierre»

#### Scenario: Oferta cerrada sin motivo
- **WHEN** la pantalla muestra una oferta cerrada que no tiene motivo
- **THEN** el bloque de la decisión indica «Cerrada por su autor» con la fecha del cierre, porque la moderación siempre registra un motivo

#### Scenario: Color según la decisión
- **WHEN** la tarjeta muestra el bloque de la decisión
- **THEN** usa un tono distinto para el rechazo, la ocultación y el cierre, y la decisión se entiende también sin el color por su texto y su borde lateral

#### Scenario: Estados sin decisión
- **WHEN** la oferta está pendiente de revisión o activa y no tiene motivo
- **THEN** la tarjeta no muestra el bloque de la decisión

#### Scenario: Abrir el diálogo de una acción
- **WHEN** el moderador elige una acción sobre una oferta
- **THEN** se abre el diálogo de acción con el título «<Acción> la oferta «<título>»» (por ejemplo «Rechazar la oferta «Cajero de tienda»»), la consecuencia en una línea, el campo del motivo obligatorio, «Cancelar» y el botón con el nombre de la acción, y la tarjeta no muestra ningún formulario

#### Scenario: Motivo obligatorio
- **WHEN** el moderador confirma el diálogo con el motivo vacío o solo de espacios
- **THEN** no se envía ninguna solicitud y bajo el campo del motivo aparece «Escribe el motivo de la decisión.»

#### Scenario: Aviso al cerrar
- **WHEN** el moderador elige cerrar una oferta
- **THEN** la consecuencia del diálogo advierte que las postulaciones abiertas pasarán a «Oferta cerrada» y que la acción no se puede deshacer, y el botón de confirmar es de tono destructivo

#### Scenario: Acción aplicada
- **WHEN** el servidor confirma la acción
- **THEN** el diálogo se cierra, se muestra un toast con el resultado (por ejemplo «Se rechazó la oferta «Cajero de tienda».»), la tarjeta se actualiza con la oferta devuelta y, si su nuevo estado ya no coincide con el filtro, la oferta sale de la lista

#### Scenario: Acción en curso
- **WHEN** la solicitud de una acción está en curso
- **THEN** el diálogo muestra «Enviando…», sus botones quedan deshabilitados y no se puede cerrar, y los botones de la pantalla quedan deshabilitados

#### Scenario: El servidor rechaza la acción
- **WHEN** el servidor responde un error a la acción, por ejemplo `OFFER_STATE_INVALID` porque otro moderador ya actuó
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones y el motivo escrito, y la oferta conserva el estado que tenía en la lista

### Requirement: Enlace de moderación desde el detalle de la oferta
El detalle público de una oferta SHALL mostrar un enlace «Moderar» solo a cuentas con rol `MODERATOR` o `ADMIN`, que abre esa oferta en la pantalla de moderación.

#### Scenario: Moderador abre una oferta
- **WHEN** un moderador o administrador abre el detalle de una oferta activa
- **THEN** ve el enlace «Moderar», que abre la pantalla de moderación con el filtro en «Activas» mostrando solo esa oferta y un aviso con la opción «Ver todas las ofertas activas»

#### Scenario: Ver todas
- **WHEN** el moderador activa «Ver todas las ofertas activas»
- **THEN** la pantalla muestra todas las ofertas del filtro y deja de enfocar la oferta

#### Scenario: Visitante o cuenta común
- **WHEN** un visitante o una cuenta sin rol `MODERATOR` ni `ADMIN` abre el detalle de una oferta
- **THEN** no ve el enlace «Moderar»

#### Scenario: Parámetros inválidos en el enlace
- **WHEN** la pantalla de moderación recibe un estado desconocido o un identificador de oferta no numérico
- **THEN** ignora el parámetro inválido y muestra la vista inicial

### Requirement: Categorías de reporte de publicaciones
El sistema SHALL ofrecer para una publicación las categorías `SUSPICIOUS_OFFER` (oferta sospechosa), `FALSE_INFORMATION` (información falsa), `INAPPROPRIATE_CONTENT` (contenido inapropiado), `SCAM` (posible estafa), `SPAM`, `ILLEGAL` (contenido prohibido), `PRIVACY` (datos personales) y `OTHER` (otro).

#### Scenario: Reporte de oferta con categoría propia de ofertas
- **WHEN** un usuario verificado reporta una oferta con la categoría `SCAM`
- **THEN** el sistema responde `201` con el reporte en `data` y su categoría `SCAM`

#### Scenario: Reporte de oferta con categoría de usuarios
- **WHEN** un usuario reporta una oferta con la categoría `IMPERSONATION`
- **THEN** el sistema responde `400` con `code` `REPORT_CATEGORY_NOT_ALLOWED`, `data` nulo y `details` con `{ field: "category", code: "REPORT_CATEGORY_NOT_ALLOWED", msg }`
- **AND** no registra el reporte

### Requirement: Categorías de reporte de usuarios
El sistema SHALL ofrecer para un usuario las categorías `IMPERSONATION` (suplantación), `HARASSMENT` (acoso), `SUSPICIOUS_BEHAVIOR` (comportamiento sospechoso), `SCAM_ATTEMPT` (intento de estafa), `PRIVACY` (datos personales) y `OTHER` (otro). `ILLEGAL` no aplica a usuarios.

#### Scenario: Reporte de usuario con categoría propia de usuarios
- **WHEN** un usuario verificado reporta a otra cuenta con la categoría `HARASSMENT`
- **THEN** el sistema responde `201` con el reporte en `data` y su categoría `HARASSMENT`

#### Scenario: Reporte de usuario con categoría de ofertas
- **WHEN** un usuario reporta a otra cuenta con la categoría `FALSE_INFORMATION` o `ILLEGAL`
- **THEN** el sistema responde `400` con `code` `REPORT_CATEGORY_NOT_ALLOWED`, `data` nulo y `details` con `{ field: "category", code: "REPORT_CATEGORY_NOT_ALLOWED", msg }`
- **AND** no registra el reporte

#### Scenario: Categoría retirada o desconocida
- **WHEN** un usuario envía un reporte con una categoría que ya no existe, como `FRAUD`, `MISLEADING` o `ABUSIVE`, o con un texto desconocido
- **THEN** el sistema responde `400` con `code` `MALFORMED_REQUEST` y `data` nulo, como para cualquier valor desconocido de un campo cerrado del cuerpo
- **AND** no registra el reporte

### Requirement: Explicación obligatoria en la categoría Otro
El sistema SHALL exigir una explicación no vacía, tras quitar los espacios sobrantes, cuando la categoría del reporte sea `OTHER`, y SHALL aceptar la explicación como opcional en las demás categorías.

#### Scenario: Otro sin explicación
- **WHEN** un usuario envía un reporte con la categoría `OTHER` y la explicación ausente o en blanco
- **THEN** el sistema responde `400` con `code` `REPORT_EXPLANATION_REQUIRED`, `data` nulo y `details` con `{ field: "explanation", code: "REPORT_EXPLANATION_REQUIRED", msg }`
- **AND** no registra el reporte

#### Scenario: Otro con explicación
- **WHEN** un usuario envía un reporte con la categoría `OTHER` y una explicación con texto
- **THEN** el sistema responde `201` y conserva la explicación sin espacios sobrantes

#### Scenario: Otra categoría sin explicación
- **WHEN** un usuario envía un reporte con la categoría `SPAM` y sin explicación
- **THEN** el sistema responde `201` con el reporte

### Requirement: Validación de la categoría antes del objetivo
El sistema SHALL validar la categoría y la explicación del reporte antes de buscar el objetivo, y SHALL responder con el error de categoría aunque el objetivo no exista.

#### Scenario: Categoría inválida y objetivo inexistente
- **WHEN** un usuario reporta una oferta inexistente con una categoría de usuarios
- **THEN** el sistema responde `400` con `code` `REPORT_CATEGORY_NOT_ALLOWED` y no `404`

### Requirement: Migración de las categorías de reportes existentes
El sistema SHALL conservar todos los reportes existentes, con su estado y su historial, y SHALL reasignarles la categoría equivalente según su tipo de objetivo al desplegar el cambio.

#### Scenario: Reporte de oferta migrado
- **WHEN** existen reportes de ofertas con las categorías `FRAUD`, `SPAM`, `MISLEADING`, `ABUSIVE`, `ILLEGAL`, `PRIVACY` y `OTHER`
- **THEN** quedan con `SCAM`, `SPAM`, `FALSE_INFORMATION`, `INAPPROPRIATE_CONTENT`, `ILLEGAL`, `PRIVACY` y `OTHER` respectivamente

#### Scenario: Reporte de usuario migrado
- **WHEN** existen reportes de usuarios con las categorías `FRAUD`, `SPAM`, `MISLEADING`, `ABUSIVE`, `ILLEGAL`, `PRIVACY` y `OTHER`
- **THEN** quedan con `SCAM_ATTEMPT`, `SUSPICIOUS_BEHAVIOR`, `SUSPICIOUS_BEHAVIOR`, `HARASSMENT`, `OTHER`, `PRIVACY` y `OTHER` respectivamente

#### Scenario: Reportes migrados sin pérdida
- **WHEN** termina la migración
- **THEN** el número de reportes, sus estados, explicaciones, resoluciones y claves de deduplicación son los mismos que antes
- **AND** ningún reporte conserva una categoría retirada

### Requirement: Categorías de reporte en español en el panel de moderación
El panel de reportes SHALL mostrar cada categoría con su rótulo en español y el tipo de objetivo como «Oferta» o «Usuario», sin mostrar el identificador técnico.

#### Scenario: Reporte de oferta en el panel
- **WHEN** un moderador abre la lista de reportes abiertos y hay un reporte de oferta con categoría `FALSE_INFORMATION`
- **THEN** la fila muestra «Oferta #id · Información falsa»

#### Scenario: Reporte de usuario en el panel
- **WHEN** hay un reporte de usuario con categoría `IMPERSONATION`
- **THEN** la fila muestra «Usuario #id · Suplantación»

### Requirement: Resumen del objetivo en cada reporte
Cada reporte que ven los moderadores SHALL incluir un resumen de su objetivo: el título y el estado de la oferta (si es de oferta), y el identificador, el nombre y el estado de la cuenta contactable (el autor de la oferta o la cuenta reportada). El resumen SHALL NOT incluir teléfono ni datos del reportante.

#### Scenario: Reporte de oferta con resumen
- **WHEN** un moderador consulta `GET /admin/reports` y hay un reporte de la oferta «Limpieza de hogares» (estado `ACTIVE`) de la cuenta 108
- **THEN** el reporte lleva `target` con `title` «Limpieza de hogares», `offerStatus` `ACTIVE`, `accountId` 108, `accountName` y `accountStatus`
- **AND** la respuesta conserva el sobre `ApiResponse` con la página `{ content, page }`, el mismo orden y la misma lista blanca de `sort`

#### Scenario: Reporte de usuario con resumen
- **WHEN** hay un reporte de la cuenta 107
- **THEN** `target` lleva `title` nulo, `offerStatus` nulo, `accountId` 107, `accountName` y `accountStatus`

#### Scenario: Sin datos de contacto ni del reportante
- **WHEN** un moderador consulta cualquier reporte
- **THEN** ninguna parte de la respuesta contiene el teléfono de la cuenta reportada ni la identidad del reportante

### Requirement: Contacto auditado desde un reporte
El sistema SHALL ofrecer a moderadores y administradores `GET /admin/reports/{id}/contact`, que devuelve el teléfono y el enlace de WhatsApp de la cuenta contactable del reporte y registra en el historial de moderación quién la contactó, a quién, desde qué reporte y cuándo. No SHALL avisar a la cuenta contactada.

#### Scenario: Moderador abre el contacto
- **WHEN** un moderador envía `GET /admin/reports/{id}/contact` sobre un reporte de una oferta
- **THEN** responde `200` con `data` que lleva `accountId`, `accountName`, `phone` y `whatsappUrl` del autor de la oferta
- **AND** `GET /admin/actions` muestra una acción `CONTACT_OPENED` sobre esa cuenta, con el moderador como actor, la fecha y un motivo que nombra el reporte y la oferta

#### Scenario: Cada apertura se registra
- **WHEN** el mismo moderador abre el contacto dos veces
- **THEN** el historial muestra dos acciones `CONTACT_OPENED`

#### Scenario: Reporte de un usuario
- **WHEN** un moderador abre el contacto de un reporte de una cuenta
- **THEN** responde `200` con los datos de esa cuenta y registra la acción sobre ella

#### Scenario: Reporte inexistente
- **WHEN** un moderador abre el contacto de un reporte que no existe
- **THEN** responde `404` con `code` `REPORT_NOT_FOUND` y `data` nulo, y no registra ninguna acción

#### Scenario: Objetivo inexistente
- **WHEN** un moderador abre el contacto de un reporte cuya oferta o cuenta ya no existe
- **THEN** responde `404` con `code` `REPORTED_OFFER_NOT_FOUND` o `REPORTED_USER_NOT_FOUND` y `data` nulo, y no registra ninguna acción

#### Scenario: Sin permiso
- **WHEN** se envía `GET /admin/reports/{id}/contact` sin sesión válida, o con una cuenta sin rol `MODERATOR` ni `ADMIN`
- **THEN** responde `401` con `code` `UNAUTHENTICATED` o `403` con `code` `ACCESS_DENIED`, con `data` nulo, y no registra ninguna acción

### Requirement: Resolver un reporte con acción sobre el objetivo
El sistema SHALL permitir resolver un reporte y aplicar en el mismo paso una acción sobre su objetivo mediante `PATCH /admin/reports/{id}/resolution` con el campo opcional `action`: `HIDE`, `CLOSE` o `REJECT` para una oferta, y `SUSPEND` (con `suspendedUntil` opcional, nulo para permanente) para una cuenta. El reporte, la acción, sus registros y sus avisos SHALL aplicarse todos o ninguno, con un solo motivo.

#### Scenario: Resolver y ocultar la oferta
- **WHEN** un moderador resuelve un reporte de una oferta `ACTIVE` con `decision` `RESOLVE`, `action` `HIDE` y un motivo
- **THEN** responde `200` con el reporte en estado `RESOLVED`
- **AND** la oferta queda `HIDDEN` con ese motivo, el historial registra la resolución y el ocultamiento, y el autor recibe el aviso de la acción y el reportante el de la resolución

#### Scenario: Resolver y cerrar la oferta
- **WHEN** un moderador resuelve con `action` `CLOSE` un reporte de una oferta con postulaciones abiertas
- **THEN** la oferta queda `CLOSED` y sus postulaciones abiertas pasan a `CLOSED`, como en un cierre de moderación

#### Scenario: Resolver y suspender la cuenta
- **WHEN** un moderador resuelve un reporte de una cuenta con `action` `SUSPEND` y `suspendedUntil` en el futuro
- **THEN** la cuenta queda suspendida hasta esa fecha, sus sesiones se revocan, y el reporte queda `RESOLVED`
- **AND** con `suspendedUntil` nulo la suspensión es permanente

#### Scenario: Resolver sin acción
- **WHEN** un moderador resuelve un reporte sin `action`
- **THEN** el sistema se comporta como antes y no modifica el objetivo

#### Scenario: Acción que no corresponde al objetivo o a la decisión
- **WHEN** un moderador envía `SUSPEND` sobre un reporte de oferta, `HIDE` sobre un reporte de cuenta, o cualquier `action` con `decision` `DISMISS`
- **THEN** responde `400` con `code` `REPORT_ACTION_NOT_ALLOWED` y `data` nulo, y el reporte sigue `OPEN`

#### Scenario: La acción falla y el reporte no se resuelve
- **WHEN** la acción no puede aplicarse, por ejemplo `HIDE` sobre una oferta `CLOSED` (`409` `OFFER_STATE_INVALID`), `SUSPEND` sobre una cuenta `ADMIN` por un moderador (`403` `ADMIN_SUSPENSION_FORBIDDEN`), una fecha pasada (`400` `SUSPENSION_END_INVALID`) o el objetivo inexistente (`404`)
- **THEN** la respuesta lleva ese estado y `code` con `data` nulo
- **AND** el reporte sigue `OPEN` y no se registra ni avisa nada

#### Scenario: Acción desconocida
- **WHEN** un moderador envía una `action` que no existe
- **THEN** responde `400` con `code` `MALFORMED_REQUEST` y `data` nulo

### Requirement: Un reporte resuelto no resuelve los demás
Resolver un reporte con o sin acción SHALL afectar solo a ese reporte; los demás reportes abiertos del mismo objetivo SHALL seguir abiertos y mostrar el estado actual del objetivo.

#### Scenario: Otro reporte sobre la misma oferta
- **WHEN** un moderador resuelve con `HIDE` un reporte de una oferta que tiene otro reporte abierto
- **THEN** el otro reporte sigue `OPEN` y su resumen muestra `offerStatus` `HIDDEN`

### Requirement: Panel de reportes con contexto y acciones
El panel de reportes SHALL mostrar por cada reporte el resumen de su objetivo, un enlace a la oferta en el panel de moderación, el botón para abrir el contacto con el aviso de que queda registrado y las acciones «Resolver» y «Descartar», que se ejecutan en el diálogo de acción. «Resolver» SHALL ofrecer en el diálogo solo las acciones sobre el objetivo que su estado admite.

#### Scenario: Reporte de oferta en el panel
- **WHEN** un moderador abre `/admin/reports` y hay un reporte de una oferta `ACTIVE`
- **THEN** la fila muestra el título, el estado de la oferta y el nombre del autor, y un enlace «Ver oferta» que abre `/admin/offers` con esa oferta y su estado
- **AND** al elegir «Resolver», el diálogo ofrece «Ocultar la oferta» y «Cerrar la oferta», y no «Rechazar»

#### Scenario: Abrir el contacto
- **WHEN** el moderador pulsa «Contactar al autor»
- **THEN** la fila muestra el teléfono y abre el enlace de WhatsApp, e indica que el acceso quedó registrado
- **AND** si la llamada falla, la fila muestra el error junto al botón y el botón vuelve a estar disponible

#### Scenario: Reporte de una cuenta en el panel
- **WHEN** hay un reporte de una cuenta
- **THEN** la fila muestra su nombre y estado, y al elegir «Resolver» el diálogo ofrece «Suspender la cuenta» con fecha de fin opcional (sin fecha es permanente) y no ofrece acciones de oferta

#### Scenario: Resolver con acción en el panel
- **WHEN** el moderador elige «Resolver», elige «Ocultar la oferta» en el diálogo, escribe el motivo y confirma
- **THEN** el reporte sale de la lista de abiertos y se muestra el toast de confirmación
- **AND** si el servidor responde un error como `OFFER_STATE_INVALID`, el diálogo muestra el motivo del error junto a sus botones y el reporte sigue en la lista

#### Scenario: Sin motivo compartido
- **WHEN** el moderador abre `/admin/reports`
- **THEN** la pantalla no muestra ningún campo de motivo fuera de un diálogo

### Requirement: Datos de verificación de la oferta en el panel de moderación
La tarjeta de una oferta en el panel de moderación SHALL mostrar siempre, sin abrir el detalle, el rango salarial, la dirección, el correo de contacto y las fechas de publicación y de última actualización, cada dato solo si existe, y SHALL abrir el detalle (descripción y responsabilidades) cuando se llega desde un enlace a una oferta concreta. La tarjeta SHALL NOT mostrar el teléfono del autor.

#### Scenario: Datos visibles sin abrir el detalle
- **WHEN** un moderador ve una oferta con salario entre 1.800.000 y 2.200.000, dirección y correo de contacto
- **THEN** la tarjeta muestra el rango salarial, la dirección, el correo de contacto, la fecha de publicación y la de última actualización, sin abrir «Ver contenido»

#### Scenario: Datos que no existen
- **WHEN** la oferta no tiene salario, dirección ni correo de contacto
- **THEN** la tarjeta no muestra esas filas ni guiones vacíos, y sí las fechas

#### Scenario: Rango salarial parcial
- **WHEN** la oferta solo tiene salario mínimo o solo máximo
- **THEN** la tarjeta muestra «Desde» o «Hasta» con ese valor

#### Scenario: Llegada desde un enlace a una oferta
- **WHEN** el moderador abre `/admin/offers?offerId=27&status=ACTIVE`
- **THEN** la tarjeta de esa oferta aparece con su descripción y sus responsabilidades visibles, sin pulsar «Ver contenido»

#### Scenario: Llegada desde la lista
- **WHEN** el moderador abre `/admin/offers` sin `offerId`
- **THEN** el detalle de cada tarjeta aparece cerrado

#### Scenario: Sin teléfono del autor
- **WHEN** la tarjeta muestra los datos de la oferta
- **THEN** no incluye el teléfono del autor; para contactarlo se usa el contacto auditado desde un reporte

### Requirement: Quién ve la acción de reportar
La interfaz SHALL mostrar «Reportar» solo a una persona con sesión, cuenta activa y teléfono verificado que no sea el titular del objetivo. Con sesión pero sin verificar SHALL mostrar «Verifica tu cuenta para reportar» y a un visitante SHALL ofrecerle iniciar sesión.

#### Scenario: Cuenta verificada
- **WHEN** una cuenta activa y verificada abre una oferta ajena
- **THEN** ve las acciones «Reportar oferta» y «Reportar al autor»

#### Scenario: Titular del objetivo
- **WHEN** la persona autora abre su propia oferta
- **THEN** no ve «Reportar oferta» ni «Reportar al autor»

#### Scenario: Cuenta sin verificar
- **WHEN** una cuenta con sesión pero sin teléfono verificado, o no activa, abre una oferta
- **THEN** en lugar de «Reportar» ve el aviso «Verifica tu cuenta para reportar», sin formulario

#### Scenario: Visitante
- **WHEN** un visitante abre una oferta
- **THEN** en lugar de «Reportar» ve un enlace para iniciar sesión

#### Scenario: Una sola consulta de la cuenta por pantalla
- **WHEN** una pantalla muestra varias acciones de reportar, como la lista de postulaciones recibidas
- **THEN** la cuenta se consulta una sola vez con `GET /me` y todas las acciones usan ese resultado

### Requirement: Reportar la oferta y a su autor desde el detalle
El detalle de una oferta SHALL ofrecer reportar la oferta (objetivo `OFFER` con el id de la oferta) y reportar a su autor (objetivo `USER` con el `authorId` de la oferta), cada uno con su propio formulario.

#### Scenario: Reportar la oferta
- **WHEN** una cuenta verificada elige «Reportar oferta», una categoría de ofertas y envía
- **THEN** la interfaz envía `POST /reports` con `targetType` `OFFER` y el id de la oferta

#### Scenario: Reportar al autor
- **WHEN** una cuenta verificada elige «Reportar al autor», una categoría de usuarios y envía
- **THEN** la interfaz envía `POST /reports` con `targetType` `USER` y el `authorId` de la oferta

### Requirement: Reportar al postulante desde las postulaciones recibidas
La pantalla de postulaciones recibidas SHALL ofrecer a la empresa titular reportar a cada postulante (objetivo `USER` con su `applicantId`), con categorías de usuarios.

#### Scenario: Reportar a un postulante
- **WHEN** la empresa elige «Reportar» en la fila de un postulante, una categoría y envía
- **THEN** la interfaz envía `POST /reports` con `targetType` `USER` y el `applicantId` de esa fila

#### Scenario: Un formulario por fila
- **WHEN** la empresa abre el diálogo de reportar de un postulante, lo cancela y abre el de otro
- **THEN** el segundo nace sin categoría ni explicación, y el envío de una fila no cambia el estado de las demás

### Requirement: Reportar la oferta desde Mis postulaciones
La pantalla de Mis postulaciones SHALL ofrecer a la persona postulada reportar la oferta de cada postulación (objetivo `OFFER` con su `offerId`).

#### Scenario: Reportar una oferta a la que se postuló
- **WHEN** la persona postulada elige «Reportar oferta» en una de sus postulaciones, una categoría de ofertas y envía
- **THEN** la interfaz envía `POST /reports` con `targetType` `OFFER` y el `offerId` de esa postulación

### Requirement: Formulario de reporte
El formulario de reporte SHALL abrirse en el diálogo de acción, con la categoría como campo propio, solo con las categorías del tipo de objetivo y su rótulo en español, y la explicación como motivo: hasta 1000 caracteres con contador, obligatoria cuando la categoría es «Otro (indicar)» y opcional en las demás. Los errores de campo SHALL mostrarse bajo su campo.

#### Scenario: Categorías según el objetivo
- **WHEN** el diálogo es de una oferta
- **THEN** ofrece oferta sospechosa, información falsa, contenido inapropiado, posible estafa, spam, contenido prohibido, datos personales y otro
- **AND** si es de una cuenta ofrece suplantación, acoso, comportamiento sospechoso, intento de estafa, datos personales y otro

#### Scenario: Abrir el diálogo
- **WHEN** una persona elige «Reportar oferta» o «Reportar al autor»
- **THEN** se abre el diálogo con el nombre de la acción como título, una línea que dice que el equipo lo revisará y que la persona recibirá un aviso cuando se resuelva, el selector de categoría, la explicación opcional con su contador, «Cancelar» y el botón «Reportar»; la pantalla no muestra ningún formulario inline

#### Scenario: Categoría sin elegir
- **WHEN** el diálogo se abre o la persona vuelve a «Elige una categoría»
- **THEN** el botón «Reportar» queda deshabilitado hasta que elija una categoría

#### Scenario: Otro sin explicación antes de enviar
- **WHEN** la persona elige «Otro (indicar)», deja la explicación vacía o en blanco y confirma
- **THEN** el diálogo muestra «Indica de qué se trata» bajo la explicación y no llama al servidor

#### Scenario: Explicación opcional
- **WHEN** la persona elige una categoría distinta de «Otro (indicar)» y confirma sin explicación
- **THEN** el reporte se envía sin explicación, y el campo muestra «(opcional)»

#### Scenario: Error de campo del servidor
- **WHEN** el servidor responde `400` con `details` para `category` o `explanation`
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones y conserva la categoría y la explicación escritas

#### Scenario: Envío en curso
- **WHEN** el diálogo se está enviando
- **THEN** sus campos y su botón quedan deshabilitados con el texto «Enviando…», no se puede cerrar y vuelven a estar disponibles cuando el servidor responde con un error

#### Scenario: Un diálogo por objetivo
- **WHEN** la persona abre el diálogo de reportar la oferta, lo cancela y abre el de reportar al autor
- **THEN** el segundo nace sin la categoría ni la explicación del primero

### Requirement: Resultado del reporte en la interfaz
La interfaz SHALL informar el envío con un toast que indique que el equipo lo revisará y que la persona recibirá un aviso cuando se resuelva, SHALL sustituir la acción de esa pantalla por un marcador que impida reportar de nuevo lo mismo, y SHALL explicar cada error conocido del servidor dentro del diálogo, junto a sus botones.

#### Scenario: Reporte enviado
- **WHEN** el servidor responde `201` al reporte
- **THEN** el diálogo se cierra, se muestra el toast «Reporte enviado. Lo revisaremos y te avisaremos cuando se resuelva.» y el botón de reportar se sustituye por el marcador «Reporte enviado · en revisión», que no ofrece enviar el mismo reporte en esa pantalla

#### Scenario: Reporte duplicado
- **WHEN** el servidor responde `409` con `code` `REPORT_ALREADY_OPEN`
- **THEN** el diálogo se cierra sin mostrar un error, se muestra el toast informativo «Ya reportaste esto y sigue en revisión.» y el botón se sustituye por el marcador «Ya reportado · en revisión»

#### Scenario: Cuenta no habilitada
- **WHEN** el servidor responde `403` con `code` `VERIFIED_ACCOUNT_REQUIRED`
- **THEN** el diálogo sigue abierto con «Verifica tu cuenta para reportar» junto a sus botones

#### Scenario: Reporte a la propia cuenta
- **WHEN** el servidor responde `400` con `code` `CANNOT_REPORT_OWN_ACCOUNT`
- **THEN** el diálogo sigue abierto con «No puedes reportar tu propia cuenta» junto a sus botones

#### Scenario: Objetivo que ya no existe o error inesperado
- **WHEN** el servidor responde `404` con `code` `REPORTED_OFFER_NOT_FOUND` o `REPORTED_USER_NOT_FOUND`, o cualquier otro error
- **THEN** el diálogo muestra el mensaje del servidor, o «No fue posible enviar el reporte» si no hay uno, junto a sus botones, y sigue abierto para reintentar con lo escrito

#### Scenario: El marcador es de esa acción
- **WHEN** la pantalla muestra dos acciones de reportar, por ejemplo la oferta y su autor, y la persona reporta la oferta
- **THEN** solo la acción de la oferta se sustituye por el marcador y la del autor sigue disponible

#### Scenario: Sin mensaje fijo
- **WHEN** el reporte se envía
- **THEN** la pantalla no deja un mensaje fijo de resultado: el aviso es el toast y el marcador

### Requirement: Envío a revisión por reportes
Al alcanzar el umbral, el sistema SHALL pasar la oferta a `PENDING_REVIEW`, marcarla como reportada, registrar la acción con el actor `SYSTEM` y avisar al autor de que su oferta está en revisión por reportes, sin revelar quiénes reportaron.

#### Scenario: La oferta deja de ser pública
- **WHEN** una oferta `ACTIVE` alcanza el umbral
- **THEN** su estado es `PENDING_REVIEW`, `GET /offers/{offerId}` responde `404` con `code` `OFFER_NOT_FOUND` y deja de aparecer en `GET /offers`

#### Scenario: Registro y aviso
- **WHEN** el sistema envía una oferta a revisión por reportes
- **THEN** `GET /admin/actions` muestra una acción `SENT_TO_REVIEW` sobre la oferta con actor `SYSTEM` y el número de reportes en el motivo
- **AND** el autor recibe un aviso con esa acción y ese motivo, que no incluye la identidad ni las explicaciones de quienes reportaron

#### Scenario: Aparece en la cola de moderación
- **WHEN** un moderador envía `GET /admin/offers` sin `status`
- **THEN** la oferta enviada a revisión por reportes aparece en la cola de pendientes, indicada como reportada

#### Scenario: Reportes simultáneos
- **WHEN** dos reportes que cruzan el umbral llegan a la vez
- **THEN** la oferta pasa a revisión una sola vez, con un solo registro y un solo aviso

### Requirement: Cascada de los reportes al decidir sobre una oferta
Cuando un moderador decide sobre una oferta, el sistema SHALL resolver en la misma operación todos los reportes abiertos de esa oferta con el mismo motivo: `RESOLVED` al rechazarla u ocultarla, y `DISMISSED` al aprobarla, restaurarla o cerrarla. La cascada SHALL aplicarse a cualquier vía de decisión, incluida la resolución de un reporte con acción.

#### Scenario: Rechazar u ocultar
- **WHEN** un moderador rechaza u oculta una oferta con tres reportes abiertos
- **THEN** los tres reportes quedan `RESOLVED` con el motivo de la decisión
- **AND** cada persona que reportó recibe el aviso de resolución con ese motivo, y el historial registra la resolución de cada reporte

#### Scenario: Aprobar o restaurar
- **WHEN** un moderador aprueba o restaura una oferta reportada
- **THEN** sus reportes abiertos quedan `DISMISSED` con el motivo de la decisión, la oferta deja de estar marcada como reportada y las personas que reportaron reciben el aviso

#### Scenario: Cerrar
- **WHEN** un moderador cierra una oferta con reportes abiertos
- **THEN** los reportes quedan `DISMISSED` con un motivo que indica que la oferta se cerró, y no cuentan como reportes válidos

#### Scenario: Resolver un reporte con acción
- **WHEN** un moderador resuelve un reporte de una oferta con la acción `HIDE` y la oferta tiene otros dos reportes abiertos
- **THEN** el reporte elegido y los otros dos quedan `RESOLVED`, cada uno con su aviso, y la oferta queda `HIDDEN`

#### Scenario: Descartar un reporte no decide sobre la oferta
- **WHEN** un moderador descarta un reporte sin acción
- **THEN** los demás reportes abiertos de la oferta siguen abiertos y la oferta no cambia

#### Scenario: Una decisión que falla no resuelve nada
- **WHEN** la decisión sobre la oferta no puede aplicarse, por ejemplo `409` `OFFER_STATE_INVALID`
- **THEN** ningún reporte cambia de estado y no se registra ni avisa nada

#### Scenario: Sin reportes
- **WHEN** un moderador decide sobre una oferta sin reportes abiertos
- **THEN** la decisión se aplica como hasta ahora, sin registros ni avisos de reportes

### Requirement: Cola de reportes con el mismo umbral
La cola agrupada de reportes SHALL marcar `reviewRequired` en las ofertas cuyo número de reportes abiertos alcanza el mismo umbral configurable que envía las ofertas a revisión.

#### Scenario: Marca de revisión requerida
- **WHEN** un moderador consulta `GET /admin/reports/queue` y una oferta alcanza el umbral
- **THEN** su elemento lleva `reviewRequired` verdadero y el de una oferta por debajo, falso

### Requirement: Marca de oferta reportada en el panel de moderación
La tarjeta de una oferta reportada en el panel de moderación SHALL indicarlo con la marca «Reportada» y un enlace a los reportes abiertos.

#### Scenario: Oferta enviada a revisión por reportes
- **WHEN** un moderador abre `/admin/offers` y hay una oferta reportada pendiente de revisión
- **THEN** su tarjeta muestra «Reportada» y el enlace «Ver reportes», que abre `/admin/reports`

#### Scenario: Oferta que no está reportada
- **WHEN** la tarjeta es de una oferta que nunca se marcó por reportes
- **THEN** no muestra la marca ni el enlace

#### Scenario: Después de decidir
- **WHEN** el moderador aprueba, rechaza, oculta, restaura o cierra la oferta reportada
- **THEN** la tarjeta deja de mostrar la marca

### Requirement: Marcar un aviso como leído
El sistema SHALL permitir a la persona marcar como leído uno de sus avisos de moderación mediante `PATCH /notifications/{id}/read`, que fija su fecha de lectura y responde con el aviso. La operación SHALL ser idempotente: repetirla conserva la fecha de lectura original.

#### Scenario: Marcar un aviso nuevo
- **WHEN** una persona autenticada envía `PATCH /notifications/{id}/read` sobre un aviso propio sin leer
- **THEN** responde 200 con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío, `timestamp` y `path`) y `data` con el aviso, con `readAt` igual al instante de la operación

#### Scenario: Marcar un aviso ya leído
- **WHEN** la persona envía `PATCH /notifications/{id}/read` sobre un aviso propio que ya tiene `readAt`
- **THEN** responde 200 con el sobre completo y `data` con el aviso, y su `readAt` no cambia

#### Scenario: Aviso de otra persona o inexistente
- **WHEN** la persona envía `PATCH /notifications/{id}/read` con el id de un aviso de otra persona o que no existe
- **THEN** responde 404 con `code` `NOTICE_NOT_FOUND` y `data` null, y ningún aviso cambia

#### Scenario: Identificador inválido
- **WHEN** la persona envía `PATCH /notifications/abc/read`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Sin sesión
- **WHEN** una petición sin sesión válida envía `PATCH /notifications/{id}/read`
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

### Requirement: Marcar todos los avisos como leídos
El sistema SHALL permitir a la persona marcar como leídos todos sus avisos sin leer mediante `PATCH /notifications/mine/read`, sin afectar los de otras personas ni cambiar la fecha de los ya leídos.

#### Scenario: Marcar todos
- **WHEN** una persona con avisos sin leer envía `PATCH /notifications/mine/read`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` null, y todos sus avisos quedan con `readAt`

#### Scenario: Sin avisos sin leer
- **WHEN** una persona sin avisos sin leer envía `PATCH /notifications/mine/read`
- **THEN** responde 200 con el sobre completo y `data` null, y ningún aviso cambia

#### Scenario: Los avisos ajenos no cambian
- **WHEN** una persona envía `PATCH /notifications/mine/read` y otra persona tiene avisos sin leer
- **THEN** los avisos de la otra persona siguen sin `readAt`

#### Scenario: Sin sesión al marcar todos
- **WHEN** una petición sin sesión válida envía `PATCH /notifications/mine/read`
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

### Requirement: Conteo de avisos sin leer
El sistema SHALL informar cuántos avisos sin leer tiene la persona mediante `GET /notifications/mine/unread-count`, que cuenta solo los avisos propios sin fecha de lectura.

#### Scenario: Con avisos sin leer
- **WHEN** una persona con tres avisos, uno de ellos leído, envía `GET /notifications/mine/unread-count`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` `{ count: 2 }`

#### Scenario: Sin avisos
- **WHEN** una persona sin avisos envía `GET /notifications/mine/unread-count`
- **THEN** responde 200 con el sobre completo y `data` `{ count: 0 }`

#### Scenario: Sin sesión al contar
- **WHEN** una petición sin sesión válida envía `GET /notifications/mine/unread-count`
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

### Requirement: Pantalla Mis avisos
La interfaz SHALL ofrecer en `/notices` (solo con sesión) la lista paginada de los avisos de la persona, del más reciente al más antiguo, con un rótulo en español de lo ocurrido, el motivo, la fecha y su condición de nuevo o leído. Abrir un aviso sin leer SHALL marcarlo como leído.

#### Scenario: Lista con avisos
- **WHEN** una persona con avisos abre `/notices`
- **THEN** la pantalla lista sus avisos con el rótulo de lo ocurrido (por ejemplo «Tu oferta fue ocultada»), el motivo y la fecha, y distingue visualmente los nuevos de los leídos

#### Scenario: Sin avisos en la pantalla
- **WHEN** una persona sin avisos abre `/notices`
- **THEN** la pantalla muestra un estado vacío que lo indica

#### Scenario: Abrir un aviso nuevo
- **WHEN** la persona abre un aviso nuevo
- **THEN** la interfaz llama a `PATCH /notifications/{id}/read`, el aviso pasa a leído y el indicador de la cabecera baja en uno

#### Scenario: Marcar todos desde la pantalla
- **WHEN** la persona elige «Marcar todos como leídos»
- **THEN** la interfaz llama a `PATCH /notifications/mine/read`, todos los avisos pasan a leídos y el indicador de la cabecera desaparece; mientras la solicitud está en curso la acción queda deshabilitada y, si falla, vuelve a quedar disponible con el error junto al botón

#### Scenario: Aviso de una oferta
- **WHEN** un aviso tiene como objetivo una oferta
- **THEN** ofrece un enlace a `/my-offers`, donde la oferta muestra su estado y su motivo

#### Scenario: Acción sin rótulo conocido
- **WHEN** un aviso trae una acción para la que la interfaz no tiene rótulo, como las de apelación
- **THEN** la pantalla muestra el rótulo genérico «Aviso de moderación» con su motivo y no falla

#### Scenario: Error al cargar
- **WHEN** falla la carga de los avisos
- **THEN** la pantalla muestra el error con la opción de reintentar y no queda en estado de carga

#### Scenario: Sin sesión en la pantalla
- **WHEN** una persona sin sesión abre `/notices`
- **THEN** la interfaz la lleva al inicio de sesión

### Requirement: Aviso y registro de la revocación de una verificación
El sistema SHALL avisar a la empresa de la revocación de su verificación con un aviso de moderación y SHALL registrar en el historial de moderación la revocación y la inactivación de cada oferta, con quien las hizo, el motivo y el instante.

#### Scenario: La empresa recibe un aviso
- **WHEN** se revoca la verificación de una empresa
- **THEN** la empresa recibe un aviso de moderación sobre su cuenta con la acción `COMPANY_VERIFICATION_REVOKED` y el motivo, visible en `GET /notifications/mine`, que la interfaz rotula «Se revocó la verificación de tu empresa»

#### Scenario: El historial registra la revocación
- **WHEN** se revoca la verificación de una empresa con dos ofertas `JOB` activas
- **THEN** `GET /admin/actions` muestra un registro `COMPANY_VERIFICATION_REVOKED` sobre la cuenta, con el moderador como actor y el motivo, y un registro `INACTIVATED` por cada una de las dos ofertas, con el mismo actor y motivo

#### Scenario: Todo o nada
- **WHEN** la revocación falla en cualquier paso
- **THEN** la verificación sigue `VERIFIED`, la cuenta conserva el rol, las ofertas conservan su estado y no se registra ningún aviso ni acción

### Requirement: Advertir a una cuenta
El sistema SHALL permitir a un moderador o administrador advertir a una cuenta mediante `POST /admin/accounts/{id}/warnings` con un motivo obligatorio de hasta 1000 caracteres. Advertir NO SHALL cambiar el estado de la cuenta ni cerrar sus sesiones, y una cuenta puede recibir varias advertencias.

#### Scenario: Advertir a una cuenta
- **WHEN** un moderador envía `POST /admin/accounts/{id}/warnings` con un motivo sobre una cuenta existente
- **THEN** responde 201 con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío, `timestamp` y `path`) y `data` con la acción registrada: `id`, `actorId` del moderador, `targetType` `USER`, `targetId` de la cuenta, `action` `WARN`, el motivo en `reason` y `createdAt`

#### Scenario: La cuenta sigue igual
- **WHEN** se advierte a una cuenta activa
- **THEN** la cuenta conserva su estado y sus roles, y su sesión sigue vigente

#### Scenario: Varias advertencias
- **WHEN** se advierte dos veces a la misma cuenta
- **THEN** cada `POST` responde 201 con su propia acción y la cuenta tiene dos advertencias

#### Scenario: Advertir a una cuenta suspendida
- **WHEN** se advierte a una cuenta que está suspendida
- **THEN** responde 201 con la acción registrada y la cuenta sigue suspendida

#### Scenario: Motivo ausente, en blanco o demasiado largo
- **WHEN** se envía `POST /admin/accounts/{id}/warnings` sin motivo, con el motivo en blanco o con más de 1000 caracteres
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field: reason, code, msg }`, y nada se registra

#### Scenario: Cuenta inexistente
- **WHEN** se envía `POST /admin/accounts/{id}/warnings` con un `id` que no existe
- **THEN** responde 404 con `code` `ACCOUNT_NOT_FOUND` y `data` null

#### Scenario: Identificador inválido
- **WHEN** se envía `POST /admin/accounts/abc/warnings`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Sin permiso
- **WHEN** una persona sin rol administrativo envía `POST /admin/accounts/{id}/warnings`
- **THEN** responde 403 con `code` `ACCESS_DENIED`, y sin sesión responde 401 con `code` `UNAUTHENTICATED`, ambos con `data` null

### Requirement: Registro y aviso de una advertencia
El sistema SHALL registrar cada advertencia en el historial de moderación y avisar a la cuenta advertida con un aviso `USER` / `WARN` que lleva el motivo, en una sola transacción: si algo falla no queda ni registro ni aviso.

#### Scenario: El historial registra la advertencia
- **WHEN** se advierte a una cuenta
- **THEN** `GET /admin/actions` muestra un registro `WARN` sobre esa cuenta (`USER`), con el moderador como actor, el motivo y la fecha

#### Scenario: La persona recibe un aviso
- **WHEN** se advierte a una cuenta
- **THEN** `GET /notifications/mine` de esa cuenta incluye un aviso con `targetType` `USER`, `action` `WARN` y el motivo, y cuenta como aviso sin leer

#### Scenario: La interfaz rotula el aviso
- **WHEN** la persona abre «Mis avisos» con un aviso `USER` / `WARN`
- **THEN** la lista lo rotula «Recibiste una advertencia de moderación», con su motivo

#### Scenario: Todo o nada
- **WHEN** advertir falla en cualquier paso
- **THEN** no queda registro en el historial ni aviso para la cuenta

### Requirement: Protección de administradores al advertir
El sistema SHALL permitir advertir a una cuenta con rol `ADMIN` solo a un administrador. El rol del actor se lee de la cuenta y no del token. Advertir NO SHALL aplicar la regla de la última cuenta administradora activa, que es propia de la suspensión.

#### Scenario: Un moderador no advierte a un administrador
- **WHEN** un moderador que no es administrador envía `POST /admin/accounts/{id}/warnings` sobre una cuenta `ADMIN`
- **THEN** responde 403 con `code` `ADMIN_WARNING_FORBIDDEN` y `data` null, y nada se registra

#### Scenario: Un administrador advierte a otro
- **WHEN** un administrador envía `POST /admin/accounts/{id}/warnings` sobre otra cuenta `ADMIN`, aunque sea la única administradora activa
- **THEN** responde 201 con la acción registrada

#### Scenario: Un moderador advierte a una cuenta que no es administradora
- **WHEN** un moderador envía `POST /admin/accounts/{id}/warnings` sobre una cuenta con rol `MODERATOR` o `EMPLOYER`
- **THEN** responde 201 con la acción registrada

### Requirement: Conteo de advertencias de una cuenta
El sistema SHALL informar `warningCount` en cada cuenta que devuelve la administración (`GET /admin/accounts` y las respuestas de suspender y restaurar), contado desde las acciones `WARN` del historial de esa cuenta y sin ninguna otra fuente.

#### Scenario: Cuenta sin advertencias
- **WHEN** una cuenta nunca fue advertida
- **THEN** su `warningCount` es 0

#### Scenario: Cuenta advertida
- **WHEN** una cuenta fue advertida tres veces
- **THEN** su `warningCount` es 3 en `GET /admin/accounts`, y no cambia con las advertencias de otras cuentas ni con otras acciones del historial

#### Scenario: El listado informa el conteo de cada cuenta
- **WHEN** un moderador envía `GET /admin/accounts`
- **THEN** responde 200 con el sobre completo y `data` con la página `{ content, page: { size, number, totalElements, totalPages } }`, cada cuenta con los mismos campos de siempre más su `warningCount`, ordenadas por `id` por defecto

#### Scenario: Suspender y restaurar informan el conteo
- **WHEN** se suspende o se restaura una cuenta advertida dos veces
- **THEN** la respuesta 200 incluye `warningCount` 2

#### Scenario: Paginación o permisos inválidos al listar
- **WHEN** se envía `GET /admin/accounts?sort=otro`, o lo envía una persona sin rol administrativo o sin sesión
- **THEN** responde 400 con `code` `INVALID_PARAMETER`, 403 con `code` `ACCESS_DENIED` o 401 con `code` `UNAUTHENTICATED`, con `data` null

### Requirement: Advertir desde la pantalla de cuentas
La pantalla de cuentas (`/admin/users`) SHALL mostrar el número de advertencias de cada cuenta y ofrecer «Advertir» en las cuentas que no están suspendidas. «Advertir» SHALL abrir el diálogo de acción, que pide el motivo y cuyo resultado se informa con un toast.

#### Scenario: Mostrar las advertencias
- **WHEN** un moderador abre la pantalla de cuentas
- **THEN** cada cuenta muestra «Advertencias: N» con su `warningCount`

#### Scenario: Advertir con motivo
- **WHEN** la persona elige «Advertir» en una cuenta, escribe un motivo en el diálogo «Advertir a <nombre>» y confirma
- **THEN** la interfaz envía `POST /api/admin/accounts/{id}/warnings` con el motivo recortado y, al recibir 201, cierra el diálogo, suma una advertencia al conteo de esa cuenta y muestra el toast «Se advirtió a <nombre>.»

#### Scenario: El diálogo explica la consecuencia
- **WHEN** se abre el diálogo para advertir
- **THEN** indica en una línea que la persona recibirá un aviso con ese motivo

#### Scenario: Advertir sin motivo
- **WHEN** la persona confirma el diálogo de advertir con el motivo vacío o solo de espacios
- **THEN** la interfaz no envía la solicitud y muestra bajo el campo del motivo «Escribe el motivo de la advertencia.»

#### Scenario: Cuenta suspendida
- **WHEN** una cuenta está suspendida
- **THEN** la interfaz ofrece «Restaurar» y no ofrece «Advertir» para ella

#### Scenario: Advertencia en curso
- **WHEN** la advertencia se está enviando
- **THEN** el diálogo bloquea su cierre, no permite una segunda solicitud y apaga «Enviando…» al terminar, también si falla

#### Scenario: Falla al advertir
- **WHEN** el servidor rechaza o falla al advertir
- **THEN** el diálogo sigue abierto con el mensaje de error junto a sus botones y el motivo escrito, el conteo no cambia y permite reintentar

### Requirement: Suspender y restaurar desde la pantalla de cuentas
«Suspender» y «Restaurar» de la pantalla de cuentas SHALL abrir el diálogo de acción con el motivo obligatorio y SHALL informar su resultado con un toast. La pantalla NO SHALL tener un campo de motivo propio ni un mensaje fijo de resultado.

#### Scenario: Suspender con motivo
- **WHEN** la persona elige «Suspender» en una cuenta, escribe un motivo en el diálogo «Suspender a <nombre>» y confirma
- **THEN** la interfaz envía `PATCH /api/admin/accounts/{id}/suspension` con `suspendedUntil` nulo y el motivo recortado y, al recibir 200, cierra el diálogo, reemplaza la cuenta por la de la respuesta y muestra el toast «Se suspendió a <nombre>.»

#### Scenario: Restaurar con motivo
- **WHEN** la persona elige «Restaurar» en una cuenta suspendida, escribe un motivo en el diálogo «Restaurar a <nombre>» y confirma
- **THEN** la interfaz envía `PATCH /api/admin/accounts/{id}/restore` con el motivo recortado y, al recibir 200, cierra el diálogo, reemplaza la cuenta por la de la respuesta y muestra el toast «Se restauró a <nombre>.»

#### Scenario: El diálogo de suspender es destructivo
- **WHEN** se abre el diálogo para suspender
- **THEN** su botón usa el estilo destructivo y el diálogo explica que la cuenta perderá el acceso y se cerrarán sus sesiones

#### Scenario: Suspender o restaurar sin motivo
- **WHEN** la persona confirma el diálogo de suspender o de restaurar con el motivo vacío o solo de espacios
- **THEN** la interfaz no envía la solicitud y muestra bajo el campo del motivo «Escribe el motivo de la suspensión.» o «Escribe el motivo de la restauración.»

#### Scenario: El servidor rechaza la acción
- **WHEN** el servidor rechaza suspender, por ejemplo con `LAST_ACTIVE_ADMIN`, o restaurar
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones y el motivo escrito, y la cuenta no cambia

#### Scenario: El foco tras cambiar los botones de la fila
- **WHEN** el diálogo se cierra y la cuenta cambió sus botones, porque suspender reemplaza «Advertir» y «Suspender» por «Restaurar» y restaurar hace lo contrario
- **THEN** el foco va al primer botón de la fila de esa cuenta

#### Scenario: Sin campo ni mensaje fijos
- **WHEN** un moderador abre la pantalla de cuentas
- **THEN** la página no muestra un campo de motivo compartido ni deja un mensaje fijo tras una acción

### Requirement: Resolver y descartar un reporte desde el diálogo
«Resolver» y «Descartar» SHALL abrir el diálogo de acción con el motivo obligatorio, nombrando el reporte y su objetivo, y SHALL informar su resultado con un toast. El motivo escrito para un reporte NO SHALL aplicarse a otro.

#### Scenario: Resolver sin acción sobre el objetivo
- **WHEN** el moderador elige «Resolver» en el reporte de la oferta «Cajero de tienda», deja «Solo resolver», escribe un motivo y confirma
- **THEN** la interfaz envía `PATCH /api/admin/reports/{id}/resolution` con `decision` `RESOLVE`, sin `action` y con el motivo recortado, y al recibir 200 cierra el diálogo, retira el reporte de la lista y muestra el toast «Reporte resuelto.»

#### Scenario: Resolver con acción sobre la oferta
- **WHEN** el moderador elige «Resolver», elige «Ocultar la oferta» en el diálogo, escribe un motivo y confirma
- **THEN** la interfaz envía `decision` `RESOLVE`, `action` `HIDE` y el motivo recortado, y al recibir 200 cierra el diálogo, retira el reporte de la lista y muestra el toast

#### Scenario: Suspender la cuenta al resolver
- **WHEN** el moderador resuelve el reporte de una cuenta con «Suspender la cuenta» y una fecha de fin
- **THEN** el diálogo muestra el campo de la fecha, que se envía como `suspendedUntil` en formato ISO-8601 UTC, y sin fecha se envía nulo

#### Scenario: Acción sobre el objetivo no válida
- **WHEN** el diálogo de resolver tiene «Suspender la cuenta» elegida con una fecha de fin que ya pasó
- **THEN** el botón «Resolver» queda deshabilitado hasta que la fecha sea válida

#### Scenario: Descartar
- **WHEN** el moderador elige «Descartar», escribe un motivo y confirma
- **THEN** la interfaz envía `decision` `DISMISS` sin `action`, y al recibir 200 cierra el diálogo, retira el reporte de la lista y muestra el toast «Reporte descartado.»

#### Scenario: El diálogo nombra el reporte
- **WHEN** se abre el diálogo de un reporte
- **THEN** el título nombra la acción y el objetivo («Resolver el reporte de «Cajero de tienda»», «Descartar el reporte de Ana Torres») y, si el reporte no trae resumen del objetivo, su número

#### Scenario: Motivo vacío
- **WHEN** el moderador confirma con el motivo vacío o solo de espacios
- **THEN** no se envía nada y bajo el campo aparece «Escribe el motivo de la resolución.»

#### Scenario: El motivo no pasa a otro reporte
- **WHEN** el moderador escribe un motivo en el diálogo de un reporte, cancela y abre el diálogo de otro
- **THEN** el campo del motivo está vacío

#### Scenario: El servidor rechaza la resolución
- **WHEN** el servidor responde un error como `OFFER_STATE_INVALID`
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones, el motivo y los campos propios conservados, y el reporte sigue en la lista

### Requirement: Categorías en la interfaz de administración
La pantalla `/admin/categories` SHALL informar con un toast el resultado de crear, renombrar y desactivar una categoría, y SHALL ejecutar renombrar y desactivar en el diálogo de acción. El error de carga del listado SHALL quedarse en la pantalla, separado del resultado de una acción.

#### Scenario: Crear una categoría
- **WHEN** la persona escribe un nombre y pulsa «Crear categoría» y el servidor responde 201
- **THEN** la categoría aparece en la lista ordenada, el campo se vacía y se muestra el toast «Se creó la categoría «<nombre>».»

#### Scenario: Falla la creación
- **WHEN** el servidor rechaza la creación o no responde
- **THEN** el error aparece junto al botón «Crear categoría», el nombre escrito se conserva, el indicador «Creando…» se apaga y la persona puede reintentar

#### Scenario: Renombrar en el diálogo
- **WHEN** la persona elige «Renombrar» en la categoría «Ventas», escribe un nombre nuevo en el campo del diálogo «Renombrar la categoría «Ventas»» y confirma
- **THEN** la interfaz envía el nombre recortado, y al recibir 200 cierra el diálogo, reemplaza la categoría por la de la respuesta y muestra el toast «Se renombró la categoría «<nombre nuevo>».»

#### Scenario: Nombre vacío o sin cambios
- **WHEN** el campo del nombre del diálogo está vacío, solo tiene espacios o es igual al nombre actual
- **THEN** el botón de confirmar queda deshabilitado

#### Scenario: Falla el renombrado
- **WHEN** el servidor rechaza el renombrado
- **THEN** el diálogo sigue abierto con el mensaje junto a sus botones y el nombre escrito, y la categoría no cambia

#### Scenario: Desactivar con confirmación
- **WHEN** la persona elige «Desactivar» en una categoría activa
- **THEN** se abre el diálogo «Desactivar la categoría «<nombre>»» sin campo de motivo, con la consecuencia («Dejará de estar disponible para nuevas ofertas y no se puede reactivar desde aquí.»), el foco en «Cancelar» y el botón «Desactivar» de tono destructivo, y no se envía nada hasta que confirme

#### Scenario: Categoría desactivada
- **WHEN** la persona confirma y el servidor responde 200
- **THEN** el diálogo se cierra, la categoría se muestra «Inactiva», sin los botones de desactivar, y se muestra el toast «Se desactivó la categoría «<nombre>».»

#### Scenario: Error de carga del listado
- **WHEN** falla la carga de las categorías
- **THEN** el error se muestra en la pantalla junto al listado, con la opción de reintentar, y no en un toast, y no se mezcla con el resultado de ninguna acción

#### Scenario: Sin ventana del navegador
- **WHEN** la persona renombra o desactiva una categoría
- **THEN** la interfaz no usa `window.prompt` ni `window.confirm`
