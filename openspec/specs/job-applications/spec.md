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
