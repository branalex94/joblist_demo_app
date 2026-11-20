# Spec Delta

## ADDED Requirements

### Requirement: Contacto del autor de una oferta de servicio
El sistema SHALL ofrecer `GET /offers/{offerId}/contact`, que devuelve el teléfono del autor y su enlace de WhatsApp solo a una cuenta autenticada, activa y con teléfono verificado, y solo para ofertas `SERVICE` en estado activo cuyo autor tenga la cuenta activa.

#### Scenario: Cuenta verificada consulta el contacto
- **WHEN** una cuenta activa con teléfono verificado envía `GET /offers/{offerId}/contact` de una oferta `SERVICE` activa que no es suya
- **THEN** responde 200 con el sobre `ApiResponse` completo (`code` OK, `msg`, `details` vacío, `timestamp` y `path`) y `data` `{ phone, whatsappUrl }` con el teléfono del autor y su enlace de WhatsApp

#### Scenario: Visitante sin sesión
- **WHEN** se envía `GET /offers/{offerId}/contact` sin sesión válida
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null, sin teléfono ni enlace

#### Scenario: Cuenta sin teléfono verificado o no activa
- **WHEN** una cuenta autenticada sin teléfono verificado, suspendida o no activa envía `GET /offers/{offerId}/contact`
- **THEN** responde 403 con `code` `VERIFIED_ACCOUNT_REQUIRED` y `data` null, sin teléfono ni enlace

#### Scenario: Oferta inexistente, no activa o de autor no activo
- **WHEN** una cuenta verificada envía `GET /offers/{offerId}/contact` de una oferta que no existe, que no está activa o cuyo autor no tiene la cuenta activa
- **THEN** responde 404 con `code` `OFFER_NOT_FOUND` y `data` null

#### Scenario: Oferta de empleo
- **WHEN** una cuenta verificada envía `GET /offers/{offerId}/contact` de una oferta `JOB` activa
- **THEN** responde 409 con `code` `OFFER_CONTACT_NOT_AVAILABLE` y `data` null, y el contacto de la empresa sigue entregándose solo por la postulación

#### Scenario: Autor consulta su propia oferta
- **WHEN** el autor envía `GET /offers/{offerId}/contact` de su propia oferta `SERVICE`
- **THEN** responde 409 con `code` `CANNOT_CONTACT_OWN_OFFER` y `data` null, y la consulta no se registra ni cuenta para el límite

#### Scenario: Identificador inválido
- **WHEN** se envía `GET /offers/abc/contact`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

### Requirement: Contacto de servicio fuera de las respuestas públicas
El sistema SHALL NOT incluir el teléfono ni el enlace de WhatsApp del autor de una oferta `SERVICE` en `GET /offers`, `GET /offers/{offerId}` ni en ninguna otra respuesta pública; solo se entrega por `GET /offers/{offerId}/contact`.

#### Scenario: Detalle y listados públicos de un servicio
- **WHEN** cualquier persona consulta `GET /offers` o `GET /offers/{offerId}` con una oferta `SERVICE` activa
- **THEN** la respuesta no incluye teléfono ni enlace de WhatsApp del autor

### Requirement: Contacto del servicio en el detalle de la oferta
El detalle de una oferta `SERVICE` SHALL mostrar a la persona autenticada una acción «Ver contacto» que consulta el contacto solo al activarla, y a la persona sin sesión el mensaje «Inicia sesión y verifica tu cuenta para ver el contacto» con acceso al inicio de sesión.

#### Scenario: Persona verificada ve el contacto
- **WHEN** una persona autenticada activa «Ver contacto» y el backend responde con el contacto
- **THEN** el detalle muestra el teléfono y un enlace «Contactar por WhatsApp» que abre `whatsappUrl` en una pestaña nueva con `rel="noopener noreferrer"`

#### Scenario: Visitante sin sesión
- **WHEN** una persona sin sesión abre el detalle de una oferta `SERVICE`
- **THEN** ve el mensaje «Inicia sesión y verifica tu cuenta para ver el contacto» con el enlace al inicio de sesión, sin el aviso «Inicia sesión para postularte» de las ofertas de empleo, y no se hace ninguna consulta de contacto

#### Scenario: Rechazo del backend
- **WHEN** el backend responde `VERIFIED_ACCOUNT_REQUIRED`, `CANNOT_CONTACT_OWN_OFFER` o `CONTACT_REVEAL_LIMIT`
- **THEN** el detalle muestra el mensaje del error y no muestra teléfono ni enlace

#### Scenario: Oferta de empleo
- **WHEN** una persona abre el detalle de una oferta `JOB`
- **THEN** el detalle no muestra la acción «Ver contacto»
