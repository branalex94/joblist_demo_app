# Spec Delta

## MODIFIED Requirements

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

## ADDED Requirements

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
