# Tasks

## 1. Backend: enlace de WhatsApp en el contacto del postulante

- [x] 1.1 Agregar `app.contact.default-country-code` (`APP_CONTACT_DEFAULT_COUNTRY_CODE`, `57`) y `app.contact.whatsapp-message` (`APP_CONTACT_WHATSAPP_MESSAGE`, con `{title}`) en `application.properties` y documentarlas en `docs/deploy-render.md`; verificar que el arranque del backend las resuelve (`WhatsAppLinkBuilderTest`).
- [x] 1.2 Crear `WhatsAppLinkBuilder` (normaliza el teléfono, aplica el indicativo por defecto, codifica el mensaje) con `WhatsAppLinkBuilderTest`: teléfono con `+`, de 10 dígitos sin `+`, con espacios o guiones, y un título con tildes, comillas y `&`; verificar con esa prueba.
- [x] 1.3 Agregar `whatsappUrl` a `ApplicantContactResponse` y construirlo en `JobApplicationService.applicantContact` sin tocar la autorización; ampliar `JobApplicationServiceTest` (el enlace sale con el título de la oferta) y verificar con esa prueba.
- [x] 1.4 Ampliar `ApplicationsContractTest` para `GET /applications/{id}/contact`: 200 con `{ phone, whatsappUrl }` y los seis campos del sobre, 403 `VERIFIED_COMPANY_REQUIRED`, 404 `APPLICATION_NOT_FOUND`, 401 `UNAUTHENTICATED` y 400 `INVALID_PARAMETER`; verificar con `ApplicationsContractTest`.
- [x] 1.5 Documentar el nuevo campo y los errores en `docs/api.md`; alinear `ApplicantContact` en `applications-api.service.ts` y su spec, y `scripts/e2e-api.ps1` (comprobar que `whatsappUrl` empieza por `https://wa.me/` y contiene el teléfono del postulante); verificar ejecutando el script contra el backend local.

## 2. Backend: correo empresarial por oferta

- [x] 2.1 Crear la migración `V5__add_offer_contact_email.sql` (`contact_email varchar(254)` nullable) siguiendo `docs/database-migrations.md`; verificar con el arranque del backend sobre Testcontainers (`OffersContractTest`).
- [x] 2.2 Agregar `contactEmail` a `JobOffer`, `OfferRequest` (`@Email`, `@Size(max = 254)`), `OfferResponse` y `PublicOfferResponse`, normalizado como `address` (recorte, vacío a `null`); verificar con `OfferServiceTest`.
- [x] 2.3 Agregar `ErrorCode.CONTACT_EMAIL_NOT_ALLOWED` (400) con su fila en `docs/api.md` y aplicarlo en `OfferService.create` y `update` para ofertas `SERVICE`; cubrir con `OfferServiceTest` (JOB con correo, JOB sin correo, SERVICE con correo) y verificar con `ErrorCatalogDocTest`.
- [x] 2.4 Ampliar `OffersContractTest`: 201 con `contactEmail`, 400 `VALIDATION_FAILED` con `details` del campo, 400 `CONTACT_EMAIL_NOT_ALLOWED` en `POST` y `PATCH`, y `contactEmail` en el detalle público y en los listados; verificar con `OffersContractTest` y `OfferSearchIntegrationTest`.
- [x] 2.5 Documentar `contactEmail` en `docs/api.md` y alinear `scripts/e2e-api.ps1` (publicar el empleo con correo y leerlo en el detalle público); verificar ejecutando el script.

## 3. Frontend

- [x] 3.1 Mostrar el enlace "Contactar por WhatsApp" junto al teléfono revelado en `employer-applications-page` (`target="_blank"`, `rel="noopener noreferrer"`); verificar con el spec del componente.
- [x] 3.2 Agregar `contactEmail` a `OfferRequest`, `PublicOffer` y `OwnOffer`, y el campo de correo opcional en `publish-offer-page` solo para el tipo `JOB` (al editar, se carga el valor); verificar con el spec del componente.
- [x] 3.3 Mostrar el correo como enlace `mailto:` en `offer-detail-page` cuando exista; verificar con el spec del componente.

## 4. Verificación final

- [x] 4.1 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida), `ng test` y `ng build` sin pruebas omitidas, `scripts/e2e-api.ps1` contra el backend reconstruido, y comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`.
