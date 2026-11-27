# Spec Delta

## ADDED Requirements

### Requirement: Ofertas de empleo de una empresa revocada
El sistema SHALL pasar a `INACTIVE`, en la misma operación en que se revoca la verificación de una empresa, todas las ofertas `JOB` en `ACTIVE` de esa cuenta, con el motivo de la revocación como motivo de la oferta. Una oferta `INACTIVE` NO SHALL ser pública ni recibir postulaciones. El sistema NO SHALL tocar las ofertas de servicio (`SERVICE`) ni las que no estén `ACTIVE`.

#### Scenario: Se inactivan las ofertas de empleo activas
- **WHEN** se revoca la verificación de una empresa con ofertas `JOB` activas
- **THEN** cada una pasa a `INACTIVE` con el motivo de la revocación en `reviewReason`, deja de aparecer en `GET /offers` y su detalle responde 404 `OFFER_NOT_FOUND`

#### Scenario: Ofertas que no cambian
- **WHEN** la empresa también tiene una oferta `SERVICE` activa, una oferta `JOB` en `PENDING_REVIEW`, `HIDDEN` o `CLOSED`
- **THEN** esas ofertas conservan su estado

#### Scenario: No se admiten postulaciones
- **WHEN** una persona intenta postularse a una oferta `INACTIVE`
- **THEN** responde 409 con `code` `OFFER_NOT_AVAILABLE` y `data` null

#### Scenario: La autora ve el motivo
- **WHEN** la empresa abre «Mis ofertas» tras la revocación
- **THEN** cada oferta inactivada muestra su estado y el motivo

#### Scenario: Las postulaciones abiertas se conservan
- **WHEN** una oferta tenía postulaciones `SUBMITTED` o `IN_REVIEW` al inactivarse
- **THEN** conservan su estado

#### Scenario: Revocación sin ofertas activas
- **WHEN** la empresa no tiene ofertas `JOB` activas
- **THEN** la revocación se completa sin cambios en ofertas

### Requirement: Recuperar una oferta inactivada tras reverificarse
El sistema SHALL permitir a la autora editar una oferta `JOB` `INACTIVE` solo mientras tenga el rol `EMPLOYER`, y al guardarla SHALL pasarla a `PENDING_REVIEW` para que moderación la apruebe.

#### Scenario: Editar sin estar verificada
- **WHEN** la empresa revocada intenta editar una oferta `JOB` `INACTIVE`
- **THEN** responde 403 con `code` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` y `data` null, y la oferta no cambia

#### Scenario: Editar después de reverificarse
- **WHEN** la empresa, de nuevo verificada, guarda una oferta `JOB` `INACTIVE`
- **THEN** responde 200 con la oferta en `PENDING_REVIEW`, y deja de ser privada solo cuando moderación la aprueba
