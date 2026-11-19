# Spec Delta

## ADDED Requirements

### Requirement: Solicitante en la solicitud de verificación
La respuesta de una solicitud de verificación de empresa SHALL incluir `requesterName`, el nombre completo de la cuenta solicitante. NO SHALL incluir el teléfono ni otro dato de contacto de la cuenta. Toda ruta que devuelve la solicitud (`GET` y `POST /api/me/company-verification`, `GET /api/admin/company-verifications/pending` y `PATCH /api/admin/company-verifications/{id}`) SHALL usar la misma forma.

#### Scenario: Cola de pendientes con solicitante
- **WHEN** un moderador o administrador consulta `GET /api/admin/company-verifications/pending`
- **THEN** responde `200` con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío) y `data` es una página `{ content, page: { size, number, totalElements, totalPages } }` ordenada por `submittedAt` ascendente con `id` de desempate, y cada elemento incluye `id`, `accountId`, `requesterName`, `companyName`, `taxId`, `status`, `reviewReason`, `submittedAt`, `reviewedAt` y `reviewedBy`

#### Scenario: Sin datos de contacto del solicitante
- **WHEN** se devuelve cualquier solicitud de verificación
- **THEN** el cuerpo no contiene el teléfono de la cuenta solicitante

#### Scenario: Misma forma al crear y al consultar
- **WHEN** una cuenta crea su solicitud con `POST /api/me/company-verification` y luego la consulta con `GET /api/me/company-verification`
- **THEN** el `201` y el `200` devuelven en `data` los mismos campos, incluido `requesterName` con el nombre de esa cuenta

#### Scenario: Cola sin sesión o sin permiso
- **WHEN** `GET /api/admin/company-verifications/pending` se llama sin sesión válida o con una cuenta sin rol `MODERATOR` ni `ADMIN`
- **THEN** responde `401` con `code` `UNAUTHENTICATED`, o `403` con `code` `ACCESS_DENIED`, con `data` `null`

#### Scenario: Orden de cola inválido
- **WHEN** `GET /api/admin/company-verifications/pending` recibe un `sort` fuera de `submittedAt` o `id`
- **THEN** responde `400` con `code` `INVALID_PARAMETER` y `data` `null`

### Requirement: Revisión de verificación de empresa en la interfaz
La interfaz SHALL indicar en cada solicitud que el motivo es opcional al aprobar y obligatorio al rechazar. La interfaz SHALL ofrecer la página `/admin/company-verifications`, accesible solo a cuentas administrativas, con las solicitudes pendientes de la más antigua a la más reciente. Cada solicitud SHALL mostrar empresa, NIT, nombre del solicitante y fecha de solicitud, y SHALL permitir aprobar o rechazar. El motivo SHALL ser opcional al aprobar y obligatorio al rechazar.

#### Scenario: Listado de pendientes
- **WHEN** un moderador o administrador abre `/admin/company-verifications`
- **THEN** la interfaz muestra cada solicitud pendiente con empresa, NIT, solicitante y fecha, sin teléfono

#### Scenario: Sin solicitudes pendientes
- **WHEN** no hay solicitudes pendientes
- **THEN** la interfaz muestra «No hay solicitudes de verificación pendientes.»

#### Scenario: Aprobar sin motivo
- **WHEN** la persona aprueba una solicitud sin escribir motivo
- **THEN** la interfaz envía `PATCH /api/admin/company-verifications/{id}` con `approved` `true`, el servidor responde `200` con la solicitud en estado `VERIFIED`, el solicitante recibe el rol `EMPLOYER` y la interfaz retira la solicitud de la lista y confirma la decisión

#### Scenario: Aprobar con motivo
- **WHEN** la persona aprueba una solicitud escribiendo un motivo
- **THEN** la interfaz envía el motivo recortado junto con `approved` `true` y retira la solicitud de la lista

#### Scenario: Rechazar con motivo
- **WHEN** la persona rechaza una solicitud escribiendo un motivo
- **THEN** la interfaz envía `approved` `false` con el motivo, el servidor responde `200` con la solicitud en estado `REJECTED` y el motivo en `reviewReason`, y la interfaz retira la solicitud de la lista

#### Scenario: Rechazar sin motivo
- **WHEN** la persona intenta rechazar una solicitud con el motivo vacío o solo espacios
- **THEN** la interfaz no envía la solicitud, marca como inválido el campo de motivo de esa solicitud, muestra junto a él el aviso «Escribe el motivo del rechazo.» y le da el foco; el aviso desaparece cuando la persona escribe un motivo

#### Scenario: Rechazo sin motivo rechazado por el servidor
- **WHEN** `PATCH /api/admin/company-verifications/{id}` recibe `approved` `false` sin motivo
- **THEN** responde `400` con `code` `REJECTION_REASON_REQUIRED` y `data` `null`

#### Scenario: Solicitud ya revisada
- **WHEN** la persona decide sobre una solicitud que otro revisor ya resolvió
- **THEN** el servidor responde `409` con `code` `VERIFICATION_REQUEST_NOT_PENDING`, la interfaz muestra que la solicitud ya no está pendiente y la retira de la lista

#### Scenario: Solicitud inexistente
- **WHEN** `PATCH /api/admin/company-verifications/{id}` recibe un `id` que no existe
- **THEN** el servidor responde `404` con `code` `VERIFICATION_REQUEST_NOT_FOUND` y `data` `null`

#### Scenario: Decisión en curso
- **WHEN** hay una decisión en curso sobre una solicitud
- **THEN** la interfaz deshabilita las acciones de esa solicitud y no envía una segunda decisión

#### Scenario: Falla la carga o la decisión
- **WHEN** la carga de pendientes o el envío de una decisión falla por un error distinto de los anteriores
- **THEN** la interfaz muestra un mensaje de error, conserva la lista y permite reintentar

#### Scenario: Acceso sin rol administrativo
- **WHEN** una persona sin rol administrativo, o sin sesión, abre `/admin/company-verifications`
- **THEN** la interfaz envía a la persona sin sesión a `/login` y a la que no tiene rol administrativo a `/offers`

### Requirement: Enlace a la verificación de empresas en la navegación administrativa
Cada página administrativa SHALL incluir en su encabezado un enlace «Verificación de empresas» a `/admin/company-verifications`.

#### Scenario: Enlace visible
- **WHEN** una persona abre cualquiera de las páginas administrativas (ofertas, reportes, usuarios, categorías o verificación de empresas)
- **THEN** el encabezado muestra el enlace «Verificación de empresas» y al activarlo la interfaz abre `/admin/company-verifications`

### Requirement: Acceso a la sección administrativa desde la interfaz
La interfaz SHALL mostrar el enlace «Moderación», que lleva a `/admin/offers`, en la cabecera de `/offers` y de `/account` solo a una persona con sesión cuyos roles, leídos de `GET /api/me`, incluyan `ADMIN` o `MODERATOR`. La interfaz NO SHALL mostrarlo en ningún otro caso. El control de acceso a las rutas administrativas SHALL seguir a cargo del servidor y de la protección de rutas.

#### Scenario: Enlace para administrador o moderador
- **WHEN** una persona con rol `ADMIN` o `MODERATOR` abre `/offers` o `/account`
- **THEN** la cabecera muestra «Moderación» y al activarlo la interfaz abre `/admin/offers`

#### Scenario: Sin enlace para otros roles
- **WHEN** una persona cuyos roles no incluyen `ADMIN` ni `MODERATOR` (por ejemplo `USER` o `EMPLOYER`) abre `/offers` o `/account`
- **THEN** la cabecera no muestra «Moderación»

#### Scenario: Sin enlace sin sesión
- **WHEN** una persona sin sesión abre `/offers`
- **THEN** la cabecera no muestra «Moderación» y la interfaz no consulta `GET /api/me`

#### Scenario: Falla la consulta del perfil
- **WHEN** `GET /api/me` falla al decidir si mostrar el enlace
- **THEN** la cabecera no muestra «Moderación» y el resto de la página funciona con normalidad

#### Scenario: Cabecera administrativa sin cambios en el destino del login
- **WHEN** una persona con rol administrativo inicia sesión
- **THEN** la interfaz la lleva a `/offers`, desde donde puede entrar a la sección con «Moderación»
