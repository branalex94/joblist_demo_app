## ADDED Requirements

### Requirement: Identificador tributario con dígito de verificación
La solicitud de verificación de empresa SHALL identificar a la empresa con un NIT o un RUT, que se aceptan por igual, en dos campos separados: `taxId`, el número sin dígito de verificación, y `checkDigit`, el dígito de verificación. `taxId` SHALL contener solo dígitos, de 5 a 15. `checkDigit` SHALL ser un único dígito. El servidor NO SHALL aceptar puntos, guiones ni espacios dentro de `taxId`. Toda ruta que devuelve la solicitud SHALL incluir `taxId` y `checkDigit` con la misma forma.

#### Scenario: Solicitud con número y dígito separados
- **WHEN** una cuenta habilitada envía `POST /api/me/company-verification` con `companyName`, `taxId` `900123456` y `checkDigit` `7`
- **THEN** responde `201` con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío) y `data` es la solicitud en estado `PENDING` con `taxId` `900123456` y `checkDigit` `7`

#### Scenario: Misma forma al consultar
- **WHEN** la cuenta consulta `GET /api/me/company-verification`
- **THEN** responde `200` con `data` que incluye los mismos `taxId` y `checkDigit`

#### Scenario: Número con separadores
- **WHEN** `POST /api/me/company-verification` recibe un `taxId` con puntos, guiones, espacios o letras, o con menos de 5 o más de 15 dígitos
- **THEN** responde `400` con `code` `VALIDATION_FAILED`, `data` `null` y un elemento en `details` con `field` `taxId`

#### Scenario: Dígito de verificación inválido
- **WHEN** `POST /api/me/company-verification` recibe un `checkDigit` ausente, vacío, con más de un carácter o que no es un dígito
- **THEN** responde `400` con `code` `VALIDATION_FAILED`, `data` `null` y un elemento en `details` con `field` `checkDigit`

#### Scenario: Reenvío tras un rechazo
- **WHEN** una cuenta con una solicitud `REJECTED` envía de nuevo `POST /api/me/company-verification` con `taxId` y `checkDigit` válidos
- **THEN** responde `201` con la solicitud en estado `PENDING` y los nuevos `taxId` y `checkDigit`

#### Scenario: Solicitud ya activa
- **WHEN** una cuenta con una solicitud `PENDING` o `VERIFIED` envía `POST /api/me/company-verification`
- **THEN** responde `409` con `code` `VERIFICATION_REQUEST_ACTIVE` y `data` `null`

#### Scenario: Sin sesión o cuenta no habilitada
- **WHEN** `POST /api/me/company-verification` se llama sin sesión válida, o con una cuenta inactiva o sin teléfono verificado
- **THEN** responde `401` con `code` `UNAUTHENTICATED`, o `403` con `code` `VERIFIED_ACCOUNT_REQUIRED`, con `data` `null`

### Requirement: Captura del NIT o RUT en la interfaz
El formulario de verificación de empresa SHALL pedir el identificador bajo la etiqueta «NIT o RUT», con un campo para el número y otro, más corto, para el dígito de verificación. Cuando la persona escribe o pega en el campo del número un valor con el formato `número-dígito`, con o sin puntos de miles, la interfaz SHALL separar el dígito en el campo de dígito de verificación y dejar en el campo del número solo los dígitos. La interfaz SHALL mostrar el identificador de una solicitud como `número-dígito`.

#### Scenario: Pegar el identificador completo
- **WHEN** la persona pega `900.123.456-7` en el campo del número
- **THEN** el campo del número queda con `900123456` y el campo de dígito de verificación con `7`

#### Scenario: Escribir número y dígito por separado
- **WHEN** la persona escribe `900123456` en el campo del número y `7` en el de dígito de verificación y envía el formulario
- **THEN** la interfaz envía `taxId` `900123456` y `checkDigit` `7`

#### Scenario: Valores inválidos
- **WHEN** el campo del número queda con letras o con menos de 5 dígitos, o el de dígito de verificación queda vacío o con algo distinto de un dígito
- **THEN** la interfaz marca el campo, muestra un aviso junto a él y no envía la solicitud

#### Scenario: Solicitud rechazada precarga el formulario
- **WHEN** la persona abre la verificación con una solicitud `REJECTED`
- **THEN** el formulario aparece con el nombre de la empresa, el número y el dígito de verificación de esa solicitud

#### Scenario: Estado de la solicitud
- **WHEN** la persona tiene una solicitud
- **THEN** la interfaz muestra «NIT o RUT: 900123456-7»

## MODIFIED Requirements

### Requirement: Solicitante en la solicitud de verificación
La respuesta de una solicitud de verificación de empresa SHALL incluir `requesterName`, el nombre completo de la cuenta solicitante. NO SHALL incluir el teléfono ni otro dato de contacto de la cuenta. Toda ruta que devuelve la solicitud (`GET` y `POST /api/me/company-verification`, `GET /api/admin/company-verifications/pending` y `PATCH /api/admin/company-verifications/{id}`) SHALL usar la misma forma.

#### Scenario: Cola de pendientes con solicitante
- **WHEN** un moderador o administrador consulta `GET /api/admin/company-verifications/pending`
- **THEN** responde `200` con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío) y `data` es una página `{ content, page: { size, number, totalElements, totalPages } }` ordenada por `submittedAt` ascendente con `id` de desempate, y cada elemento incluye `id`, `accountId`, `requesterName`, `companyName`, `taxId`, `checkDigit`, `status`, `reviewReason`, `submittedAt`, `reviewedAt` y `reviewedBy`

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
La interfaz SHALL indicar en cada solicitud que el motivo es opcional al aprobar y obligatorio al rechazar. La interfaz SHALL ofrecer la página `/admin/company-verifications`, accesible solo a cuentas administrativas, con las solicitudes pendientes de la más antigua a la más reciente. Cada solicitud SHALL mostrar empresa, NIT o RUT con su dígito de verificación (`número-dígito`), nombre del solicitante y fecha de solicitud, y SHALL permitir aprobar o rechazar. El motivo SHALL ser opcional al aprobar y obligatorio al rechazar.

#### Scenario: Listado de pendientes
- **WHEN** un moderador o administrador abre `/admin/company-verifications`
- **THEN** la interfaz muestra cada solicitud pendiente con empresa, NIT o RUT como `número-dígito`, solicitante y fecha, sin teléfono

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
