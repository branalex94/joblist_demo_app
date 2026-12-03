# job-applications Specification

## Purpose

Gestiona postulaciones dentro de la plataforma y permite el contacto entre postulante y empresa bajo condiciones verificables de autorización y privacidad.

## Requirements

### Requirement: Registro de postulación
El sistema SHALL permitir a una persona autenticada y habilitada postularse a una oferta activa, y SHALL conservar la postulación asociada a la oferta y al postulante. Una persona SHALL tener como máximo una postulación por oferta, en cualquier estado, y NO SHALL poder postularse a su propia oferta. Una cuenta con rol `EMPLOYER` NO SHALL poder postularse a ninguna oferta; el servidor SHALL leer ese rol de la cuenta y no del token.

#### Scenario: Postulación válida
- **WHEN** una persona elegible se postula a una oferta activa
- **THEN** el sistema registra la fecha y estado de la postulación y la muestra en el historial del postulante

#### Scenario: Postulación duplicada
- **WHEN** la persona intenta postularse otra vez a la misma oferta, sea cual sea el estado de la postulación previa, incluida `ACCEPTED`
- **THEN** responde 409 con `code` `ALREADY_APPLIED` y `data` null, y no crea otra postulación

#### Scenario: Oferta no disponible
- **WHEN** una persona intenta postularse a una oferta cerrada, inactiva o no aprobada
- **THEN** el sistema rechaza la postulación

#### Scenario: Oferta propia
- **WHEN** la autora de una oferta intenta postularse a ella, tenga o no rol `EMPLOYER`
- **THEN** responde 409 con `code` `CANNOT_APPLY_TO_OWN_OFFER` y `data` null, y no crea ninguna postulación

#### Scenario: Cuenta de empresa
- **WHEN** una cuenta activa, con teléfono verificado y rol `EMPLOYER` envía `POST /applications` a una oferta activa de otra persona
- **THEN** responde 403 con el sobre de error (`code` `EMPLOYER_CANNOT_APPLY`, `data` null) y no crea ninguna postulación

#### Scenario: El rol se lee de la cuenta
- **WHEN** una cuenta con un token emitido antes de que se le concediera el rol `EMPLOYER` envía `POST /applications`
- **THEN** responde 403 `EMPLOYER_CANNOT_APPLY`, porque el servidor lee los roles vigentes de la cuenta

#### Scenario: La empresa pierde el rol
- **WHEN** se revoca la verificación de una empresa y la cuenta pierde el rol `EMPLOYER`
- **THEN** la cuenta vuelve a poder postularse a las ofertas ajenas, con las mismas reglas de cualquier persona

#### Scenario: Cuenta de empresa y oferta que no está activa
- **WHEN** una cuenta de empresa envía `POST /applications` a una oferta cerrada
- **THEN** responde 409 con `code` `OFFER_NOT_AVAILABLE` y `data` null, porque los errores de la oferta se evalúan antes que el rol

### Requirement: Gestión de postulaciones por la empresa
El sistema SHALL permitir a la empresa propietaria de la oferta consultar y actualizar el estado de sus postulaciones, sin permitirle modificar los datos de cuenta del postulante.

#### Scenario: Empresa consulta postulaciones propias
- **WHEN** la empresa propietaria consulta postulaciones de su oferta
- **THEN** el sistema devuelve las postulaciones y los datos laborales permitidos

#### Scenario: Empresa ajena consulta postulación
- **WHEN** una empresa consulta una postulación asociada a una oferta que no le pertenece
- **THEN** el sistema deniega el acceso

### Requirement: Revelación condicionada del teléfono del postulante
El sistema SHALL revelar el teléfono del postulante y su enlace de WhatsApp únicamente a la empresa verificada propietaria de la oferta después de que exista una postulación de esa persona a dicha oferta.

#### Scenario: Empresa verificada consulta contacto habilitado
- **WHEN** la empresa verificada propietaria envía `GET /applications/{applicationId}/contact` de una postulación existente
- **THEN** responde 200 con el sobre `ApiResponse` completo (`code` OK, `msg`, `details` vacío, `timestamp`, `path`) y `data` `{ phone, whatsappUrl }` con el teléfono verificado del postulante y su enlace de WhatsApp

#### Scenario: Empresa no verificada solicita contacto
- **WHEN** una empresa no verificada envía `GET /applications/{applicationId}/contact`
- **THEN** responde 403 con `code` `VERIFIED_COMPANY_REQUIRED` y `data` null, sin teléfono ni enlace

#### Scenario: No existe relación de postulación
- **WHEN** una empresa verificada envía `GET /applications/{applicationId}/contact` de una postulación a una oferta que no es suya o que no existe
- **THEN** responde 404 con `code` `APPLICATION_NOT_FOUND` y `data` null, sin teléfono ni enlace

#### Scenario: Otro usuario solicita contacto
- **WHEN** un usuario que no es la empresa verificada propietaria envía `GET /applications/{applicationId}/contact`
- **THEN** responde 403 con `code` `VERIFIED_COMPANY_REQUIRED` y `data` null, sin teléfono ni enlace

#### Scenario: Consulta sin sesión
- **WHEN** se envía `GET /applications/{applicationId}/contact` sin sesión válida
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

#### Scenario: Identificador inválido
- **WHEN** el `applicationId` no es numérico
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

### Requirement: Indicador de contacto disponible
El sistema SHALL calcular el indicador de contacto disponible en el servidor a partir de la verificación vigente de la empresa y de su relación con la oferta y postulación; el cliente SHALL NOT poder establecer ese indicador.

#### Scenario: Empresa pierde verificación
- **WHEN** se revoca la verificación de la empresa
- **THEN** el sistema deja de habilitar la consulta de teléfonos de postulantes

### Requirement: Cierre de las postulaciones abiertas al cerrar la oferta
El sistema SHALL pasar a `CLOSED` las postulaciones `SUBMITTED` e `IN_REVIEW` de una oferta en la misma operación en que esa oferta pasa a `CLOSED`, tanto cuando la cierra su autor como cuando la cierra la moderación con la acción `CLOSE`.

#### Scenario: El autor cierra la oferta
- **WHEN** el autor cierra una oferta con postulaciones `SUBMITTED` e `IN_REVIEW`
- **THEN** esas postulaciones quedan en `CLOSED` y la oferta en `CLOSED`, en una sola operación

#### Scenario: La moderación cierra la oferta
- **WHEN** un moderador envía `PATCH /admin/offers/{offerId}/moderation?action=CLOSE` sobre una oferta con postulaciones abiertas
- **THEN** responde 200 con el sobre `ApiResponse` completo y la oferta en `CLOSED`, y esas postulaciones quedan en `CLOSED`

#### Scenario: Postulaciones con resultado
- **WHEN** se cierra una oferta con postulaciones `ACCEPTED`, `REJECTED` o `WITHDRAWN`
- **THEN** esas postulaciones conservan su estado

#### Scenario: Otras ofertas
- **WHEN** se cierra una oferta
- **THEN** las postulaciones a otras ofertas, del mismo autor o de otro, no cambian

#### Scenario: El cierre se rechaza
- **WHEN** el cierre de la oferta es rechazado con 409 `OFFER_STATE_INVALID`
- **THEN** ninguna postulación de la oferta cambia de estado

### Requirement: El estado CLOSED lo asigna el sistema
El sistema SHALL NOT permitir a la empresa fijar el estado `CLOSED` de una postulación ni cambiar el estado de una postulación que ya esté `CLOSED`.

#### Scenario: La empresa intenta cerrar una postulación
- **WHEN** la empresa propietaria envía `PATCH /applications/{applicationId}/status` con `status` `CLOSED`
- **THEN** responde 409 con `code` `APPLICATION_STATUS_INVALID` y `data` null, y la postulación no cambia

#### Scenario: La empresa cambia una postulación cerrada
- **WHEN** la empresa propietaria envía `PATCH /applications/{applicationId}/status` sobre una postulación `CLOSED` con cualquier estado
- **THEN** responde 409 con `code` `APPLICATION_STATUS_INVALID` y `data` null, y la postulación sigue `CLOSED`

### Requirement: Consulta de postulaciones cerradas
El sistema SHALL devolver el estado `CLOSED` en `GET /applications/mine` y en `GET /offers/{offerId}/applications`, y la empresa verificada propietaria SHALL seguir pudiendo consultar el contacto de una postulación `CLOSED`.

#### Scenario: El postulante consulta sus postulaciones
- **WHEN** un postulante envía `GET /applications/mine` y una de sus postulaciones fue cerrada con la oferta
- **THEN** responde 200 con el sobre `ApiResponse` completo y esa postulación con `status` `CLOSED` dentro de `data.content`

#### Scenario: La empresa consulta las postulaciones de su oferta cerrada
- **WHEN** la empresa propietaria envía `GET /offers/{offerId}/applications` de una oferta cerrada
- **THEN** responde 200 con el sobre `ApiResponse` completo y las postulaciones cerradas con `status` `CLOSED` dentro de `data.content`

#### Scenario: Contacto de una postulación cerrada
- **WHEN** la empresa verificada propietaria envía `GET /applications/{applicationId}/contact` de una postulación `CLOSED`
- **THEN** responde 200 con `{ phone, whatsappUrl }`, igual que para cualquier otra postulación

### Requirement: Estado de postulación cerrada en la interfaz
Las pantallas de postulaciones SHALL mostrar el estado `CLOSED` como «Oferta cerrada» y SHALL NOT ofrecer a la empresa acciones de cambio de estado sobre una postulación `CLOSED`.

#### Scenario: El postulante ve su postulación cerrada
- **WHEN** el postulante abre «Mis postulaciones» y una postulación está en `CLOSED`
- **THEN** la muestra con el estado «Oferta cerrada» y sin el enlace «Ver oferta», porque una oferta cerrada ya no es pública

#### Scenario: La empresa ve una postulación cerrada
- **WHEN** la empresa abre las postulaciones de una oferta cerrada
- **THEN** cada postulación `CLOSED` muestra «Oferta cerrada» y ninguna acción de revisar, aceptar o rechazar

### Requirement: Identificador del postulante en las postulaciones de la empresa
El sistema SHALL incluir `applicantId` (numérico) en cada postulación que ve la empresa titular, tanto en `GET /offers/{offerId}/applications` como en la respuesta de `PATCH /applications/{applicationId}/status`, para que pueda reportar a esa persona. La respuesta SHALL NOT incluir su teléfono.

#### Scenario: Lista de postulaciones con el postulante
- **WHEN** la empresa titular envía `GET /offers/{offerId}/applications`
- **THEN** responde `200` con el sobre `ApiResponse` completo y la página `{ content, page: { size, number, totalElements, totalPages } }`
- **AND** cada elemento incluye `applicantId` numérico, y ninguno incluye teléfono ni enlace de contacto

#### Scenario: Cambio de estado devuelve el mismo objeto
- **WHEN** la empresa titular cambia el estado de una postulación con `PATCH /applications/{applicationId}/status`
- **THEN** responde `200` con el sobre completo y `data` con la postulación, incluido el mismo `applicantId` que devuelve la lista

#### Scenario: Empresa ajena
- **WHEN** una cuenta que no es titular de la oferta envía `GET /offers/{offerId}/applications`
- **THEN** responde `404` con `code` `OFFER_NOT_FOUND` y `data` nulo, sin `applicantId` de nadie

#### Scenario: Sin sesión
- **WHEN** se envía `GET /offers/{offerId}/applications` sin sesión válida
- **THEN** responde `401` con `code` `UNAUTHENTICATED` y `data` nulo

### Requirement: Consulta de la postulación propia a una oferta
El sistema SHALL permitir filtrar las postulaciones propias por oferta con el parámetro opcional `offerId` de `GET /applications/mine`, de modo que la respuesta sea la misma página paginada y contenga solo las postulaciones de la persona a esa oferta, que son cero o una.

#### Scenario: La persona ya se postuló
- **WHEN** una persona con una postulación a la oferta 7 envía `GET /applications/mine?offerId=7`
- **THEN** responde 200 con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío, `timestamp` y `path`) y `data` con la página `{ content, page: { size, number, totalElements, totalPages } }` cuyo `content` trae esa postulación

#### Scenario: La persona no se ha postulado
- **WHEN** una persona sin postulación a la oferta 7 envía `GET /applications/mine?offerId=7`
- **THEN** responde 200 con el sobre completo y `data` con `content` vacío y `totalElements` 0

#### Scenario: Postulaciones de otras personas
- **WHEN** otra persona se postuló a la oferta 7 y esta persona no
- **THEN** `GET /applications/mine?offerId=7` no incluye la postulación de la otra persona

#### Scenario: Sin filtro
- **WHEN** una persona envía `GET /applications/mine` sin `offerId`
- **THEN** responde como hasta ahora con todas sus postulaciones paginadas, de la más reciente a la más antigua

#### Scenario: Oferta que ya no es pública
- **WHEN** la persona consulta `offerId` de una oferta cerrada en la que tiene una postulación
- **THEN** responde 200 y la postulación aparece con su estado, como en el historial

#### Scenario: Filtro inválido
- **WHEN** una persona envía `GET /applications/mine?offerId=abc` o `offerId=0`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Sin sesión al filtrar
- **WHEN** una petición sin sesión válida envía `GET /applications/mine?offerId=7`
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

### Requirement: Acción de postular en el detalle de la oferta
La interfaz SHALL ofrecer «Postularme» en el detalle de una oferta de empleo solo a una persona con sesión que no es su autora, no tiene rol `EMPLOYER` y aún no tiene una postulación a ella, y en cualquier otro caso SHALL mostrar en su lugar el estado que corresponde.

#### Scenario: Persona que puede postularse
- **WHEN** una persona con sesión, que no es la autora y no tiene postulación, abre el detalle de una oferta de empleo activa
- **THEN** ve el botón «Postularme»

#### Scenario: La autora ve su oferta
- **WHEN** la autora de la oferta abre su detalle
- **THEN** no ve «Postularme»; ve «Esta es tu oferta» con un enlace a `/offers/{id}/applications`

#### Scenario: Cuenta de empresa
- **WHEN** una persona con rol `EMPLOYER` que no es la autora abre el detalle de una oferta de empleo
- **THEN** no ve «Postularme»; ve «Con una cuenta de empresa no puedes postularte. Las empresas publican ofertas y buscan trabajadores» con un enlace a «Buscar trabajadores» (`/workers`), y la interfaz no consulta su postulación a la oferta

#### Scenario: Persona que ya se postuló
- **WHEN** una persona con una postulación a la oferta, en cualquier estado (por ejemplo `ACCEPTED`), abre su detalle
- **THEN** no ve «Postularme»; ve «Ya te postulaste» con el rótulo del estado de su postulación y un enlace a «Mis postulaciones»

#### Scenario: Postulación enviada
- **WHEN** la persona se postula con éxito desde el detalle
- **THEN** la página muestra el mensaje de éxito, el botón deja de ofrecerse y pasa a mostrarse «Ya te postulaste» con el estado de la postulación creada

#### Scenario: Oferta de servicio
- **WHEN** una persona con sesión abre el detalle de una oferta de servicio
- **THEN** no ve «Postularme»: la vía es «Ver contacto»

#### Scenario: Visitante sin sesión
- **WHEN** una persona sin sesión abre el detalle de una oferta de empleo
- **THEN** ve el enlace «Inicia sesión para postularte» como hasta ahora

#### Scenario: Se decide quién es antes de ofrecer la acción
- **WHEN** el detalle aún está consultando la cuenta o la postulación de la persona
- **THEN** la zona de la acción muestra un estado de carga con texto contextual y no el botón, para que no pueda pulsarse antes de saber si corresponde

#### Scenario: Falla la consulta de la postulación
- **WHEN** falla la consulta de la postulación propia a la oferta
- **THEN** el detalle sigue mostrándose, la zona de la acción muestra el error y no ofrece el botón, y la persona puede reintentar; el servidor sigue rechazando un duplicado

### Requirement: Mis postulaciones no se ofrece a una cuenta de empresa
La interfaz SHALL NOT ofrecer «Mis postulaciones» a una cuenta con rol `EMPLOYER`: una empresa no se postula, así que su pantalla de postulaciones propias no se le ofrece ni en la navegación ni en el dashboard, y abrir su dirección la lleva al inicio. Es una regla de interfaz: `GET /applications/mine` no cambia.

#### Scenario: Empresa abre la pantalla por su dirección
- **WHEN** una persona con rol `EMPLOYER` abre `/my-applications`
- **THEN** la interfaz la lleva a `/`

#### Scenario: Persona sin rol de empresa
- **WHEN** una persona sin rol `EMPLOYER` abre `/my-applications`
- **THEN** ve «Mis postulaciones» como hasta ahora

#### Scenario: No se pudo saber el rol
- **WHEN** falla `GET /me` al abrir `/my-applications`
- **THEN** la interfaz abre «Mis postulaciones» sin redirigir, porque la lista solo contiene lo propio y el servidor decide qué devuelve

#### Scenario: La empresa pierde el rol
- **WHEN** se revoca la verificación de una empresa y la cuenta pierde el rol `EMPLOYER`
- **THEN** la persona vuelve a ver «Mis postulaciones», con el historial que ya tenía

#### Scenario: Sin sesión en Mis postulaciones
- **WHEN** una persona sin sesión abre `/my-applications`
- **THEN** la interfaz la lleva al inicio de sesión, como hasta ahora

### Requirement: Cambio de estado de una postulación en la interfaz
La pantalla de postulaciones recibidas SHALL pedir una confirmación en el diálogo de acción para «Aceptar» y «No seleccionar», que no se pueden deshacer, SHALL hacer «Marcar en revisión» con un clic directo, e SHALL informar el resultado de cada una con un toast. La pantalla NO SHALL tener una señal de mensaje fijo para el resultado ni mezclar el error de una acción con el de carga.

#### Scenario: Aceptar con confirmación
- **WHEN** la empresa elige «Aceptar» en la postulación de Ana Torres
- **THEN** se abre el diálogo «Aceptar a Ana Torres», sin motivo, que explica que la postulación pasará a «Aceptada», que no se podrá cambiar y que la persona verá el estado en «Mis postulaciones», con el foco inicial en «Cancelar»; no se envía nada hasta que confirme

#### Scenario: Aceptar confirmado
- **WHEN** la empresa confirma el diálogo de aceptar
- **THEN** la interfaz envía el cambio de estado a `ACCEPTED`, cierra el diálogo, muestra la postulación como «Aceptada» con la respuesta del servidor y muestra el toast «Se aceptó a Ana Torres.»

#### Scenario: No seleccionar con confirmación
- **WHEN** la empresa elige «No seleccionar» y confirma en el diálogo «No seleccionar a Ana Torres»
- **THEN** la interfaz envía el cambio de estado a `REJECTED`, cierra el diálogo, muestra la postulación como «No seleccionada», muestra el toast «Ana Torres quedó como «No seleccionada».» y el botón de confirmar es de tono destructivo

#### Scenario: Cancelar la confirmación
- **WHEN** la empresa cancela o pulsa Escape en cualquiera de los dos diálogos
- **THEN** no se envía nada, no se muestra un toast y la postulación conserva su estado

#### Scenario: Marcar en revisión
- **WHEN** la empresa elige «Marcar en revisión»
- **THEN** la interfaz envía el cambio de estado a `IN_REVIEW` sin abrir un diálogo, muestra la postulación como «En revisión» y el toast «La postulación de Ana Torres quedó en revisión.»

#### Scenario: Falla marcar en revisión
- **WHEN** el servidor rechaza «Marcar en revisión» o no responde
- **THEN** se muestra un toast de error con el mensaje del servidor, o «No se pudo actualizar la postulación.», que no se cierra solo, y la acción vuelve a estar disponible

#### Scenario: El servidor rechaza una confirmación
- **WHEN** el servidor responde un error al aceptar o no seleccionar, por ejemplo porque la postulación ya no admite el cambio
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones y la postulación conserva su estado

#### Scenario: Consultar el teléfono
- **WHEN** la empresa consulta el teléfono de un postulante con el contacto disponible
- **THEN** el teléfono y el enlace de WhatsApp quedan en la tarjeta, que es contenido persistente, sin toast; si la consulta falla se muestra un toast de error

#### Scenario: Error de carga
- **WHEN** falla la carga de las postulaciones
- **THEN** el error se muestra en la pantalla, junto al listado, y no en un toast, y no se muestra «Aún no se han recibido postulaciones.»

#### Scenario: El foco tras una decisión
- **WHEN** la empresa acepta o no selecciona una postulación y desaparecen sus botones
- **THEN** el foco va a la tarjeta de esa postulación o, si no existe, al encabezado de la página
