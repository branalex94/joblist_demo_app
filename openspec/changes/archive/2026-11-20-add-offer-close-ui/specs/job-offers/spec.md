# Spec Delta

## ADDED Requirements

### Requirement: Contrato del cierre de oferta
El sistema SHALL ofrecer `POST /offers/{offerId}/close`, que cierra una oferta activa del autor y devuelve la oferta cerrada, y SHALL rechazar el cierre de toda oferta que no sea activa.

#### Scenario: Autor cierra su oferta activa
- **WHEN** el autor envía `POST /offers/{offerId}/close` de su oferta activa
- **THEN** responde 200 con el sobre `ApiResponse` completo (`data` con la oferta en estado `CLOSED`, `code` OK, `msg`, `details` vacío, `timestamp` y `path`) y la oferta deja de ser pública

#### Scenario: Oferta que no está activa
- **WHEN** el autor envía `POST /offers/{offerId}/close` de una oferta pendiente de revisión, inactiva, rechazada, oculta o ya cerrada
- **THEN** responde 409 con `code` `OFFER_STATE_INVALID` y `data` null, y la oferta y sus postulaciones no cambian

#### Scenario: Oferta ajena o inexistente
- **WHEN** una persona envía `POST /offers/{offerId}/close` de una oferta que no es suya o que no existe
- **THEN** responde 404 con `code` `OFFER_NOT_FOUND` y `data` null

#### Scenario: Cierre sin sesión
- **WHEN** se envía `POST /offers/{offerId}/close` sin sesión válida
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

#### Scenario: Identificador inválido
- **WHEN** el `offerId` no es numérico
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

### Requirement: Cierre de oferta desde la interfaz
La sección «Tus ofertas» SHALL ofrecer al autor la acción «Cerrar oferta (vacante cubierta)» en sus ofertas activas, con una confirmación en la misma página, y SHALL mostrar el estado `CLOSED` como «Vacante cerrada».

#### Scenario: Autor confirma el cierre
- **WHEN** el autor activa «Cerrar oferta (vacante cubierta)» y confirma
- **THEN** la página envía `POST /offers/{offerId}/close`, muestra la oferta como «Vacante cerrada» con la respuesta del servidor y deja de ofrecer «Editar» y «Cerrar oferta» sobre ella

#### Scenario: Autor cancela la confirmación
- **WHEN** el autor activa «Cerrar oferta (vacante cubierta)» y cancela
- **THEN** no se envía ninguna solicitud y la oferta sigue activa

#### Scenario: Cierre en curso
- **WHEN** la solicitud de cierre está en curso
- **THEN** la acción de la oferta queda deshabilitada y se muestra un estado de carga con texto contextual

#### Scenario: El servidor rechaza el cierre
- **WHEN** el servidor responde un error al cierre, por ejemplo `OFFER_STATE_INVALID`
- **THEN** la página muestra el mensaje del servidor, sin bloquearse, y la oferta conserva el estado que tenía

#### Scenario: Oferta que no es activa
- **WHEN** la oferta está pendiente de revisión, inactiva, rechazada, oculta o cerrada
- **THEN** no se ofrece «Cerrar oferta (vacante cubierta)» sobre ella

### Requirement: Postulaciones de una oferta cerrada en la interfaz
La sección «Tus ofertas» SHALL seguir ofreciendo al autor el acceso a las postulaciones de una oferta mientras esté activa o cerrada.

#### Scenario: Oferta cerrada con postulaciones
- **WHEN** el autor ve una oferta cerrada
- **THEN** conserva el enlace «Postulaciones», que lleva a las postulaciones de esa oferta
