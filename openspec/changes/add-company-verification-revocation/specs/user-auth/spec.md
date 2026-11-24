# Spec Delta

## ADDED Requirements

### Requirement: Revocación de la verificación de una empresa
El sistema SHALL permitir a un moderador o administrador revocar una verificación de empresa vigente mediante `PATCH /admin/company-verifications/{id}/revocation` con un motivo obligatorio. La verificación SHALL pasar a `REVOKED` y la cuenta SHALL perder el rol `EMPLOYER` en la misma transacción.

#### Scenario: Revocar una verificación vigente
- **WHEN** un moderador envía `PATCH /admin/company-verifications/{id}/revocation` con un motivo sobre una verificación `VERIFIED`
- **THEN** responde 200 con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío, `timestamp` y `path`) y `data` con la verificación en `REVOKED`, el motivo en `reviewReason` y quién y cuándo la revocó en `reviewedBy` y `reviewedAt`, y la cuenta ya no tiene el rol `EMPLOYER`

#### Scenario: Los roles se leen de la cuenta
- **WHEN** la empresa revocada envía `GET /me` o intenta publicar una oferta `JOB`
- **THEN** `GET /me` ya no incluye `EMPLOYER` y la publicación responde 403 con `code` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`, aunque su token de acceso anterior siga vigente

#### Scenario: Se pierde el acceso al contacto de postulantes
- **WHEN** la empresa revocada consulta las postulaciones de una oferta propia
- **THEN** cada postulación trae `contactAvailable` falso y `GET /applications/{id}/contact` responde 403

#### Scenario: Verificación que no está vigente
- **WHEN** se envía `PATCH /admin/company-verifications/{id}/revocation` sobre una verificación `PENDING`, `REJECTED` o `REVOKED`
- **THEN** responde 409 con `code` `VERIFICATION_NOT_REVOCABLE` y `data` null, y nada cambia

#### Scenario: Revocar sin motivo
- **WHEN** se envía `PATCH /admin/company-verifications/{id}/revocation` con el motivo ausente o en blanco
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field: reason, code, msg }`, y nada cambia

#### Scenario: Verificación inexistente
- **WHEN** se envía `PATCH /admin/company-verifications/{id}/revocation` con un `id` que no existe
- **THEN** responde 404 con `code` `VERIFICATION_REQUEST_NOT_FOUND` y `data` null

#### Scenario: Identificador inválido
- **WHEN** se envía `PATCH /admin/company-verifications/abc/revocation`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Sin permiso
- **WHEN** una persona sin rol administrativo envía `PATCH /admin/company-verifications/{id}/revocation`
- **THEN** responde 403 con `code` `ACCESS_DENIED`, y sin sesión responde 401 con `code` `UNAUTHENTICATED`, ambos con `data` null

#### Scenario: Dos revocaciones a la vez
- **WHEN** dos moderadores revocan la misma verificación al mismo tiempo
- **THEN** una responde 200 y la otra 409 con `VERIFICATION_NOT_REVOCABLE`, y las ofertas se inactivan y el aviso se envía una sola vez

### Requirement: Listado de verificaciones por estado
El sistema SHALL listar las verificaciones de empresa por estado mediante `GET /admin/company-verifications?status=`, con `status` `PENDING` (por defecto), `VERIFIED`, `REJECTED` o `REVOKED`, paginado y de la más antigua a la más reciente.

#### Scenario: Listar las verificadas
- **WHEN** un moderador envía `GET /admin/company-verifications?status=VERIFIED`
- **THEN** responde 200 con el sobre completo y `data` con la página `{ content, page: { size, number, totalElements, totalPages } }` de las verificaciones `VERIFIED`, con el mismo objeto que devuelven las demás consultas y sin teléfonos

#### Scenario: Sin estado
- **WHEN** un moderador envía `GET /admin/company-verifications` sin `status`
- **THEN** responde como `GET /admin/company-verifications/pending`, con las `PENDING`

#### Scenario: Estado desconocido o paginación inválida
- **WHEN** se envía `GET /admin/company-verifications?status=otro` o un `sort` fuera de `submittedAt` e `id`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Sin permiso al listar
- **WHEN** una persona sin rol administrativo o sin sesión envía `GET /admin/company-verifications`
- **THEN** responde 403 con `code` `ACCESS_DENIED` o 401 con `code` `UNAUTHENTICATED`, con `data` null

### Requirement: Nueva solicitud tras una revocación
El sistema SHALL permitir a una cuenta con una verificación `REVOKED` enviar una nueva solicitud, que reutiliza su fila y vuelve a `PENDING` sin conservar el motivo ni el revisor de la revocación.

#### Scenario: Reenvío tras una revocación
- **WHEN** una cuenta con una verificación `REVOKED` envía `POST /me/company-verification` con `taxId` y `checkDigit` válidos
- **THEN** responde 201 con la solicitud en estado `PENDING` y los nuevos `taxId` y `checkDigit`

#### Scenario: Nueva aprobación
- **WHEN** un moderador aprueba esa solicitud
- **THEN** la cuenta recupera el rol `EMPLOYER` y la verificación pasa a `VERIFIED`

### Requirement: Revocación en la interfaz de moderación
La página `/admin/company-verifications` SHALL ofrecer un filtro «Pendientes» y «Verificadas». Cada verificación vigente SHALL ofrecer «Revocar verificación» con un motivo obligatorio y una confirmación antes de enviar.

#### Scenario: Ver las verificadas
- **WHEN** un moderador elige «Verificadas»
- **THEN** la interfaz muestra cada empresa verificada con empresa, NIT o RUT como `número-dígito`, solicitante y fecha de revisión, sin teléfono, y sin las acciones de aprobar ni rechazar

#### Scenario: Sin verificadas
- **WHEN** no hay verificaciones vigentes
- **THEN** la interfaz muestra «No hay empresas verificadas.»

#### Scenario: Revocar con motivo
- **WHEN** la persona escribe un motivo, elige «Revocar verificación» y confirma
- **THEN** la interfaz envía `PATCH /api/admin/company-verifications/{id}/revocation` con el motivo recortado, y al recibir 200 retira la empresa de la lista

#### Scenario: Revocar sin motivo
- **WHEN** la persona intenta revocar con el motivo vacío o solo espacios
- **THEN** la interfaz no envía la solicitud, marca como inválido el campo de motivo de esa empresa, muestra junto a él «Escribe el motivo de la revocación.» y le da el foco

#### Scenario: Confirmación explícita
- **WHEN** la persona elige «Revocar verificación» con un motivo
- **THEN** la interfaz pide confirmar y explica que la empresa perderá el rol de empresa y que sus ofertas de empleo activas quedarán inactivas, y no envía nada hasta que confirme

#### Scenario: Ya no estaba vigente
- **WHEN** el servidor responde 409 `VERIFICATION_NOT_REVOCABLE`
- **THEN** la interfaz explica que la verificación ya no estaba vigente y la retira de la lista

#### Scenario: Revocación en curso
- **WHEN** hay una revocación en curso sobre una empresa
- **THEN** la interfaz deshabilita las acciones de esa empresa, apaga el indicador cuando termina, también si falla, y no envía una segunda revocación

#### Scenario: Falla la carga o la revocación
- **WHEN** la carga o la revocación falla por otro error
- **THEN** la interfaz muestra un mensaje de error junto a la acción, conserva la lista y permite reintentar

### Requirement: Estado revocado en la pantalla de la empresa
La pantalla `/company-verification` SHALL mostrar a una cuenta con una verificación `REVOKED` el estado «Verificación revocada» con el motivo, y SHALL ofrecer volver a solicitarla con el mismo formulario que tras un rechazo.

#### Scenario: Abrir con una verificación revocada
- **WHEN** una persona con una verificación `REVOKED` abre `/company-verification`
- **THEN** ve «Verificación revocada» con el motivo de la revocación y el formulario con el que puede volver a solicitar la verificación

#### Scenario: Volver a solicitarla
- **WHEN** la persona envía el formulario
- **THEN** la interfaz muestra la solicitud en estado «En revisión»
