## MODIFIED Requirements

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

## ADDED Requirements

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
El panel de reportes SHALL mostrar por cada reporte el resumen de su objetivo, un enlace a la oferta en el panel de moderación, el botón para abrir el contacto con el aviso de que queda registrado y la opción de resolver con una acción, mostrando solo las acciones que el estado del objetivo admite.

#### Scenario: Reporte de oferta en el panel
- **WHEN** un moderador abre `/admin/reports` y hay un reporte de una oferta `ACTIVE`
- **THEN** la fila muestra el título, el estado de la oferta y el nombre del autor, y un enlace «Ver oferta» que abre `/admin/offers` con esa oferta y su estado
- **AND** ofrece resolver con «Ocultar la oferta» y «Cerrar la oferta», y no con «Rechazar»

#### Scenario: Abrir el contacto
- **WHEN** el moderador pulsa «Contactar al autor»
- **THEN** la fila muestra el teléfono y abre el enlace de WhatsApp, e indica que el acceso quedó registrado
- **AND** si la llamada falla, la fila muestra el error junto al botón y el botón vuelve a estar disponible

#### Scenario: Resolver con acción en el panel
- **WHEN** el moderador escribe el motivo, elige «Ocultar la oferta» y pulsa resolver
- **THEN** el reporte sale de la lista de abiertos y se muestra la confirmación
- **AND** si el servidor responde un error como `OFFER_STATE_INVALID`, la fila muestra el motivo del error y el reporte sigue en la lista

#### Scenario: Reporte de una cuenta en el panel
- **WHEN** hay un reporte de una cuenta
- **THEN** la fila muestra su nombre y estado, ofrece «Suspender la cuenta» con fecha de fin opcional (sin fecha es permanente) y no ofrece acciones de oferta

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
