# Spec Delta

## MODIFIED Requirements

### Requirement: Revisión de verificación de empresa en la interfaz
La interfaz SHALL ofrecer la página `/admin/company-verifications`, accesible solo a cuentas administrativas, con las solicitudes pendientes de la más antigua a la más reciente. Cada solicitud SHALL mostrar empresa, NIT o RUT con su dígito de verificación (`número-dígito`), nombre del solicitante y fecha de solicitud, y SHALL permitir aprobar o rechazar en el diálogo de acción, que indica que el motivo es opcional al aprobar y obligatorio al rechazar. El resultado SHALL informarse con un toast. La tarjeta NO SHALL tener un campo de motivo.

#### Scenario: Listado de pendientes
- **WHEN** un moderador o administrador abre `/admin/company-verifications`
- **THEN** la interfaz muestra cada solicitud pendiente con empresa, NIT o RUT como `número-dígito`, solicitante y fecha, sin teléfono y sin ningún campo de motivo en la tarjeta

#### Scenario: Sin solicitudes pendientes
- **WHEN** no hay solicitudes pendientes
- **THEN** la interfaz muestra «No hay solicitudes de verificación pendientes.»

#### Scenario: Abrir el diálogo de la decisión
- **WHEN** la persona elige «Aprobar» o «Rechazar» en la solicitud de la empresa «Almacén Sur»
- **THEN** se abre el diálogo de acción con el título «Aprobar a Almacén Sur» o «Rechazar la solicitud de Almacén Sur», la consecuencia en una línea, el campo del motivo («Motivo (opcional)» al aprobar, «Motivo del rechazo» al rechazar), «Cancelar» y el botón de la acción

#### Scenario: Aprobar sin motivo
- **WHEN** la persona aprueba una solicitud sin escribir motivo
- **THEN** la interfaz envía `PATCH /api/admin/company-verifications/{id}` con `approved` `true` y sin motivo, el servidor responde `200` con la solicitud en estado `VERIFIED`, el solicitante recibe el rol `EMPLOYER`, el diálogo se cierra, la solicitud sale de la lista y se muestra el toast «Se aprobó a Almacén Sur.»

#### Scenario: Aprobar con motivo
- **WHEN** la persona aprueba una solicitud escribiendo un motivo
- **THEN** la interfaz envía el motivo recortado junto con `approved` `true` y retira la solicitud de la lista

#### Scenario: Rechazar con motivo
- **WHEN** la persona rechaza una solicitud escribiendo un motivo
- **THEN** la interfaz envía `approved` `false` con el motivo, el servidor responde `200` con la solicitud en estado `REJECTED` y el motivo en `reviewReason`, el diálogo se cierra, la interfaz retira la solicitud de la lista y muestra el toast «Se rechazó la solicitud de Almacén Sur.»

#### Scenario: Rechazar sin motivo
- **WHEN** la persona confirma el rechazo con el motivo vacío o solo espacios
- **THEN** la interfaz no envía la solicitud y bajo el campo del motivo del diálogo aparece «Escribe el motivo del rechazo.», con el campo marcado como inválido y con el foco; el aviso desaparece cuando la persona escribe un motivo

#### Scenario: Máximo del motivo
- **WHEN** la persona escribe el motivo de una decisión
- **THEN** el campo no admite más de 500 caracteres y un contador indica cuántos quedan

#### Scenario: Rechazo sin motivo rechazado por el servidor
- **WHEN** `PATCH /api/admin/company-verifications/{id}` recibe `approved` `false` sin motivo
- **THEN** responde `400` con `code` `REJECTION_REASON_REQUIRED` y `data` `null`

#### Scenario: Solicitud ya revisada
- **WHEN** la persona confirma una decisión sobre una solicitud que otro revisor ya resolvió y el servidor responde `409` con `code` `VERIFICATION_REQUEST_NOT_PENDING` o `404` con `VERIFICATION_REQUEST_NOT_FOUND`
- **THEN** el diálogo se cierra, la interfaz retira la solicitud de la lista y muestra el toast «La solicitud ya no está pendiente.»

#### Scenario: Solicitud inexistente
- **WHEN** `PATCH /api/admin/company-verifications/{id}` recibe un `id` que no existe
- **THEN** el servidor responde `404` con `code` `VERIFICATION_REQUEST_NOT_FOUND` y `data` `null`

#### Scenario: Decisión en curso
- **WHEN** hay una decisión en curso sobre una solicitud
- **THEN** el diálogo muestra «Enviando…», deshabilita sus botones, no se puede cerrar y no envía una segunda decisión, y apaga el indicador cuando termina, también si falla

#### Scenario: Falla la carga o la decisión
- **WHEN** la carga de pendientes falla, o el envío de una decisión falla por un error distinto de los anteriores
- **THEN** si falla la carga, la interfaz muestra el error en la pantalla, junto al listado, conserva la lista y permite reintentar, sin usar un toast
- **AND** si falla la decisión, el diálogo sigue abierto con el mensaje junto a sus botones y el motivo escrito, y permite reintentar

#### Scenario: Acceso sin rol administrativo
- **WHEN** una persona sin rol administrativo, o sin sesión, abre `/admin/company-verifications`
- **THEN** la interfaz envía a la persona sin sesión a `/login` y a la que no tiene rol administrativo a `/offers`

### Requirement: Revocación en la interfaz de moderación
La página `/admin/company-verifications` SHALL ofrecer un filtro «Pendientes» y «Verificadas». Cada verificación vigente SHALL ofrecer «Revocar verificación», que abre el diálogo de acción con un motivo obligatorio y la consecuencia de la revocación, y cuyo resultado SHALL informarse con un toast. La confirmación NO SHALL ir dentro de la tarjeta.

#### Scenario: Ver las verificadas
- **WHEN** un moderador elige «Verificadas»
- **THEN** la interfaz muestra cada empresa verificada con empresa, NIT o RUT como `número-dígito`, solicitante y fecha de revisión, sin teléfono, sin un campo de motivo y sin las acciones de aprobar ni rechazar

#### Scenario: Sin verificadas
- **WHEN** no hay verificaciones vigentes
- **THEN** la interfaz muestra «No hay empresas verificadas.»

#### Scenario: Confirmación explícita
- **WHEN** la persona elige «Revocar verificación» en la empresa «Almacén Sur»
- **THEN** se abre el diálogo «Revocar la verificación de Almacén Sur», que explica que la empresa perderá el rol de empresa y que sus ofertas de empleo activas quedarán inactivas, con el campo del motivo obligatorio, «Cancelar» y el botón «Revocar» de tono destructivo, y no se envía nada hasta que confirme

#### Scenario: Revocar con motivo
- **WHEN** la persona escribe un motivo en el diálogo y confirma
- **THEN** la interfaz envía `PATCH /api/admin/company-verifications/{id}/revocation` con el motivo recortado y, al recibir 200, cierra el diálogo, retira la empresa de la lista y muestra el toast «Se revocó la verificación de Almacén Sur.»

#### Scenario: Revocar sin motivo
- **WHEN** la persona confirma la revocación con el motivo vacío o solo espacios
- **THEN** la interfaz no envía la solicitud y bajo el campo del motivo del diálogo aparece «Escribe el motivo de la revocación.», con el campo marcado como inválido y con el foco

#### Scenario: Ya no estaba vigente
- **WHEN** el servidor responde 409 `VERIFICATION_NOT_REVOCABLE` o 404 `VERIFICATION_REQUEST_NOT_FOUND`
- **THEN** el diálogo se cierra, la interfaz retira la empresa de la lista y muestra el toast «La verificación ya no estaba vigente.»

#### Scenario: Revocación en curso
- **WHEN** hay una revocación en curso sobre una empresa
- **THEN** el diálogo deshabilita sus botones y no se puede cerrar, apaga el indicador cuando termina, también si falla, y no envía una segunda revocación

#### Scenario: Falla la carga o la revocación
- **WHEN** la carga de las verificadas o la revocación falla por otro error
- **THEN** si falla la carga, la interfaz muestra el error en la pantalla, junto al listado, conserva la lista y permite reintentar, sin usar un toast
- **AND** si falla la revocación, el diálogo sigue abierto con el mensaje junto a sus botones y el motivo escrito, y permite reintentar
