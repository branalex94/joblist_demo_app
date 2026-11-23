# job-applications Specification

## Purpose

Gestiona postulaciones dentro de la plataforma y permite el contacto entre postulante y empresa bajo condiciones verificables de autorización y privacidad.

## Requirements

### Requirement: Registro de postulación
El sistema SHALL permitir a una persona autenticada y habilitada postularse a una oferta activa, y SHALL conservar la postulación asociada a la oferta y al postulante.

#### Scenario: Postulación válida
- **WHEN** una persona elegible se postula a una oferta activa
- **THEN** el sistema registra la fecha y estado de la postulación y la muestra en el historial del postulante

#### Scenario: Postulación duplicada
- **WHEN** la persona intenta postularse otra vez a la misma oferta sin que la postulación previa haya sido retirada
- **THEN** el sistema evita crear una postulación duplicada

#### Scenario: Oferta no disponible
- **WHEN** una persona intenta postularse a una oferta cerrada, inactiva o no aprobada
- **THEN** el sistema rechaza la postulación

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
