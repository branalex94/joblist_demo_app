## ADDED Requirements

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
