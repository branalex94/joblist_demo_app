# Spec Delta

## ADDED Requirements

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
