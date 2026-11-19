# Spec Delta

## MODIFIED Requirements

### Requirement: Creación de oferta
El sistema SHALL permitir crear ofertas a cuentas con perfil completo, teléfono verificado, términos aceptados y sin suspensión. Además, las ofertas de tipo `JOB` SHALL requerir que la cuenta tenga el rol `EMPLOYER` vigente; las de tipo `SERVICE` solo requieren los requisitos generales.

#### Scenario: Cuenta habilitada publica
- **WHEN** una cuenta activa, con perfil completo, teléfono verificado y términos aceptados envía `POST /offers` con `type` `SERVICE` y datos válidos
- **THEN** responde 201 con el sobre `ApiResponse` completo (`data` con la oferta asociada a su autor, `code` OK, `msg`, `details` vacío, `timestamp` y `path`) y la oferta queda sujeta a las reglas de revisión

#### Scenario: Empresa verificada publica un empleo
- **WHEN** una cuenta con rol `EMPLOYER` vigente y los requisitos generales envía `POST /offers` con `type` `JOB` y datos válidos
- **THEN** responde 201 con el sobre `ApiResponse` completo y la oferta registrada asociada a su autor

#### Scenario: Cuenta sin empresa verificada publica un empleo
- **WHEN** una cuenta sin rol `EMPLOYER` envía `POST /offers` con `type` `JOB`
- **THEN** responde 403 con `code` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`, `data` null y un `msg` que invita a verificar la empresa con NIT o RUT, y no crea la oferta

#### Scenario: Cuenta no habilitada publica
- **WHEN** una cuenta incompleta, no verificada o suspendida envía `POST /offers`, de cualquier tipo
- **THEN** responde 403 con `code` `ACCOUNT_NOT_ELIGIBLE_TO_PUBLISH` y `data` null, y no crea la oferta

#### Scenario: Publicación sin sesión
- **WHEN** se envía `POST /offers` sin sesión válida
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

#### Scenario: Cuerpo inválido
- **WHEN** un autor habilitado envía `POST /offers` con campos obligatorios ausentes o un `type` desconocido
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field, code, msg }`

### Requirement: Edición y cierre de oferta
El sistema SHALL permitir al autor editar o cerrar su oferta mientras su estado y las reglas de moderación lo permitan. Editar una oferta con `type` `JOB`, o cambiar el tipo de una oferta a `JOB`, SHALL requerir el rol `EMPLOYER` vigente; cerrar una oferta no lo requiere.

#### Scenario: Autor cierra vacante
- **WHEN** el autor cierra una oferta activa
- **THEN** el sistema marca la oferta como cerrada y deja de ofrecerla como vacante activa

#### Scenario: Usuario ajeno intenta editar
- **WHEN** una persona que no es autora envía `PATCH /offers/{id}` sobre una oferta ajena
- **THEN** responde 404 con `code` `OFFER_NOT_FOUND` y `data` null

#### Scenario: Empresa verificada edita su empleo
- **WHEN** el autor con rol `EMPLOYER` vigente envía `PATCH /offers/{id}` sobre su oferta `JOB` editable
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con la oferta actualizada

#### Scenario: Autor sin rol edita un empleo
- **WHEN** el autor sin rol `EMPLOYER` vigente envía `PATCH /offers/{id}` con `type` `JOB`, sea una oferta `JOB` existente o una `SERVICE` cuyo tipo cambia a `JOB`
- **THEN** responde 403 con `code` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` y `data` null, y la oferta no cambia

#### Scenario: Autor sin rol cierra su empleo
- **WHEN** el autor sin rol `EMPLOYER` vigente cierra su oferta `JOB`
- **THEN** el sistema la cierra con el mismo resultado que para una empresa verificada

## ADDED Requirements

### Requirement: Tipo de oferta en el formulario de publicación
El formulario de publicación SHALL ofrecer el tipo `JOB` solo a cuentas con rol `EMPLOYER` vigente, según los roles de `GET /me`.

#### Scenario: Empresa verificada elige tipo
- **WHEN** una cuenta con rol `EMPLOYER` abre el formulario
- **THEN** puede elegir entre Empleo y Servicio

#### Scenario: Cuenta sin empresa verificada
- **WHEN** una cuenta sin rol `EMPLOYER` abre el formulario
- **THEN** solo puede publicar Servicio y ve un acceso "Verificar mi empresa" que lleva a la verificación de empresa

#### Scenario: Rechazo del backend
- **WHEN** el backend responde `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`
- **THEN** el formulario muestra el mensaje y el acceso "Verificar mi empresa"
