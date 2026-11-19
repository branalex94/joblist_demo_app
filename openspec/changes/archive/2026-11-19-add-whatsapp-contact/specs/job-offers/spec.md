# Spec Delta

## MODIFIED Requirements

### Requirement: Datos de oferta
El sistema SHALL permitir registrar tipo de publicación, título o cargo, descripción, responsabilidades o servicios ofrecidos, categoría, municipio, contacto del autor, fecha y estado; rango salarial, dirección y, en las ofertas de empleo, un correo empresarial de contacto serán opcionales.

#### Scenario: Oferta válida
- **WHEN** el autor envía los campos obligatorios y valores permitidos
- **THEN** el sistema crea la oferta con fecha de publicación y estado inicial según las reglas de revisión

#### Scenario: Oferta de empleo con correo empresarial
- **WHEN** una empresa verificada envía `POST /offers` con `type` `JOB` y un `contactEmail` válido
- **THEN** responde 201 con el sobre `ApiResponse` completo y `data` con la oferta, incluido `contactEmail`

#### Scenario: Correo con formato inválido
- **WHEN** se envía `POST /offers` o `PATCH /offers/{offerId}` con un `contactEmail` que no es un correo válido o supera 254 caracteres
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field: "contactEmail", code, msg }`

#### Scenario: Oferta de servicio con correo empresarial
- **WHEN** se envía `POST /offers` o `PATCH /offers/{offerId}` con `type` `SERVICE` y un `contactEmail`
- **THEN** responde 400 con `code` `CONTACT_EMAIL_NOT_ALLOWED` y `data` null, y no crea ni cambia la oferta

## ADDED Requirements

### Requirement: Correo empresarial en la consulta de ofertas
El sistema SHALL incluir `contactEmail` (nulo si no existe) en las respuestas de consulta pública y propia de ofertas.

#### Scenario: Detalle público
- **WHEN** un visitante envía `GET /offers/{offerId}` de una oferta activa con correo empresarial
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con `contactEmail`

#### Scenario: Listados
- **WHEN** se consulta `GET /offers` o `GET /offers/mine`
- **THEN** cada elemento de `data.content` incluye `contactEmail`, nulo si la oferta no lo tiene
