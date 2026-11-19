# Spec Delta

## MODIFIED Requirements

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
