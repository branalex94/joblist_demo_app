# contact-channel Specification

## Purpose

Define cómo la plataforma genera el enlace de contacto por WhatsApp y el correo empresarial, y en qué condiciones se entrega cada canal, sin exponer datos de contacto a quien no está autorizado.

## Requirements

### Requirement: Enlace de WhatsApp del contacto autorizado
El sistema SHALL generar un enlace `https://wa.me/<numero>?text=<mensaje>` con el teléfono del postulante en dígitos E.164 sin `+`, y SHALL entregarlo solo en las mismas condiciones en que entrega el teléfono.

#### Scenario: Teléfono con indicativo
- **WHEN** el teléfono guardado es `+573001234567`
- **THEN** el enlace usa el número `573001234567`

#### Scenario: Teléfono nacional sin indicativo
- **WHEN** el teléfono guardado es `3001234567`, sin `+` y de 10 dígitos
- **THEN** el enlace antepone el indicativo por defecto configurado y usa `573001234567`

#### Scenario: Mensaje prellenado
- **WHEN** se genera el enlace para una postulación a la oferta "Auxiliar de bodega"
- **THEN** el parámetro `text` contiene la plantilla configurada con el título de la oferta, codificada para URL

### Requirement: WhatsApp solo de la empresa al postulante
El sistema SHALL NOT entregar al postulante ningún teléfono ni enlace de WhatsApp de la empresa.

#### Scenario: Postulante consulta una oferta
- **WHEN** un postulante consulta el detalle de la oferta a la que se postuló
- **THEN** la respuesta no incluye teléfono ni enlace de WhatsApp del autor de la oferta

### Requirement: Correo empresarial opcional
El sistema SHALL permitir que una oferta de empleo incluya un correo empresarial opcional como canal para que los postulantes escriban a la empresa, y SHALL mostrarlo en el detalle público de la oferta.

#### Scenario: Oferta con correo
- **WHEN** una oferta de empleo tiene `contactEmail`
- **THEN** su detalle público lo incluye

#### Scenario: Oferta sin correo
- **WHEN** una oferta no tiene `contactEmail`
- **THEN** su detalle público devuelve `contactEmail` nulo

### Requirement: Enlace de WhatsApp del autor de un servicio
El sistema SHALL generar para el contacto de una oferta `SERVICE` el mismo tipo de enlace `https://wa.me/<numero>?text=<mensaje>` con el teléfono del autor, normalizado como el del postulante y con la plantilla configurada con el título de la oferta, y SHALL entregarlo solo en las condiciones de `GET /offers/{offerId}/contact`.

#### Scenario: Teléfono del autor con indicativo
- **WHEN** el autor de la oferta "Plomería a domicilio" tiene el teléfono `+573001234567`
- **THEN** el enlace usa el número `573001234567` y su parámetro `text` contiene la plantilla con el título "Plomería a domicilio", codificada para URL

#### Scenario: Teléfono nacional sin indicativo
- **WHEN** el teléfono guardado del autor es `3001234567`
- **THEN** el enlace antepone el indicativo por defecto configurado y usa `573001234567`

### Requirement: Contacto de servicio solo a cuentas verificadas
El sistema SHALL entregar el teléfono y el enlace de WhatsApp del autor de una oferta `SERVICE` únicamente a cuentas autenticadas, activas y con teléfono verificado, y SHALL NOT entregarlos a visitantes ni a cuentas sin verificar.

#### Scenario: Cuenta sin verificar
- **WHEN** una cuenta sin teléfono verificado solicita el contacto de una oferta `SERVICE` activa
- **THEN** no recibe teléfono ni enlace y la respuesta es 403 con `code` `VERIFIED_ACCOUNT_REQUIRED`

#### Scenario: Cuenta verificada
- **WHEN** una cuenta activa con teléfono verificado solicita el contacto de una oferta `SERVICE` activa de otra persona
- **THEN** recibe el teléfono del autor y su enlace de WhatsApp

### Requirement: Registro de consultas de contacto
El sistema SHALL registrar cada consulta de contacto de una oferta `SERVICE` que entregue el teléfono, con la cuenta que consulta, la oferta y el instante, y SHALL NOT registrar las consultas rechazadas ni las que el autor hace de su propia oferta.

#### Scenario: Consulta entregada
- **WHEN** una cuenta verificada obtiene el contacto de una oferta `SERVICE`
- **THEN** queda un registro con esa cuenta, esa oferta y el instante de la consulta

#### Scenario: Consulta rechazada
- **WHEN** la consulta termina en 401, 403, 404, 409 o 429
- **THEN** no se crea ningún registro

### Requirement: Límite diario de contactos revelados
El sistema SHALL limitar a un máximo configurable por defecto de 30 las ofertas `SERVICE` distintas cuyo contacto puede obtener una misma cuenta en una ventana móvil de 24 horas, y SHALL responder 429 con `code` `CONTACT_REVEAL_LIMIT` a la consulta de una oferta nueva cuando se alcanza el límite.

#### Scenario: Límite alcanzado
- **WHEN** una cuenta ya obtuvo el contacto de 30 ofertas distintas en las últimas 24 horas y solicita el de una oferta diferente
- **THEN** responde 429 con `code` `CONTACT_REVEAL_LIMIT` y `data` null, sin teléfono ni enlace, y no crea registro

#### Scenario: Oferta ya revelada en la ventana
- **WHEN** una cuenta que alcanzó el límite vuelve a solicitar el contacto de una oferta cuyo contacto ya obtuvo en las últimas 24 horas
- **THEN** responde 200 con `{ phone, whatsappUrl }` y la consulta no cuenta como una oferta nueva para el límite

#### Scenario: Ventana vencida
- **WHEN** pasan más de 24 horas desde las consultas que agotaron el límite
- **THEN** la cuenta puede volver a obtener el contacto de ofertas nuevas
