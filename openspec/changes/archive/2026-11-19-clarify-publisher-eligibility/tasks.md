# Tasks

## 1. Backend: elegibilidad por tipo de oferta

- [x] 1.1 Agregar `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` (403, mensaje que invita a verificar la empresa con NIT o RUT) en `ErrorCode` y su fila en `docs/api.md`; verificar con `ErrorCatalogDocTest`.
- [x] 1.2 Agregar la regla de publicación por tipo en `UserAccount` (`JOB` exige rol `EMPLOYER`) con su prueba unitaria; verificar con la prueba de `UserAccount`.
- [x] 1.3 Aplicar la regla en `OfferService.create` y `update` (error general primero, luego el del rol; `close` sin cambios) y cubrir con `OfferServiceTest`: servicio con cuenta común, empleo con y sin rol, cambio de `SERVICE` a `JOB` sin rol, empleo existente sin rol y cierre sin rol.
- [x] 1.4 Añadir a `OffersContractTest` el 201 de `SERVICE` y de `JOB` con `EMPLOYER`, y el 403 `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` (seis campos del sobre, `data` null, sin `status`/`statusCode`/`error`) en `POST` y `PATCH`; verificar con `OffersContractTest`.
- [x] 1.5 Actualizar `docs/api.md` (requisitos de `POST /offers` y `PATCH /offers/{id}` según el tipo) y `scripts/e2e-api.ps1` (publicar `JOB` solo con empresa verificada, `SERVICE` con cuenta común); verificar ejecutando el script contra el backend local.

## 2. Frontend: formulario de publicación

- [x] 2.1 En `publish-offer-page`, leer los roles de `GET /me`; sin `EMPLOYER`, ofrecer solo Servicio (valor inicial `SERVICE`) y mostrar el acceso "Verificar mi empresa" hacia `/company-verification`; con `EMPLOYER`, ambos tipos. Verificar con el spec del componente.
- [x] 2.2 Mostrar el mensaje y el acceso cuando el backend responde `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`; verificar con el spec del componente.

## 3. Verificación final

- [x] 3.1 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida) y `ng test` y `ng build` del frontend sin pruebas omitidas; comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`.
