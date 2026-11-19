# Design

## Context

- `JobApplicationService.applicantContact` ya autoriza (empresa activa con verificación `VERIFIED` y dueña de la oferta de la postulación) y devuelve `ApplicantContactResponse(phone)`. La autorización no cambia.
- Los teléfonos se registran con `+?[1-9]\d{7,14}`, así que pueden estar guardados con o sin `+`.
- `OfferRequest`, `OfferResponse` y `PublicOfferResponse` no tienen campo de correo; `JobOffer.update` y el constructor reciben los campos uno a uno. La última migración es `V4`.
- La configuración del backend se lee con `@Value` desde `application.properties`, con variables de entorno y valor por defecto.
- Ver proposal.md para decisiones de producto y supuestos.

## Goals / Non-Goals

**Goals:**
- Un único componente que arma el enlace de WhatsApp, reutilizable por `add-service-offer-contact`.
- Mantener la autorización del contacto exactamente donde está.

**Non-Goals:**
- WhatsApp Business API, perfil de empresa, o contacto del postulante hacia la empresa por WhatsApp.
- Cambiar quién puede consultar el contacto o límites de uso (eso es `add-service-offer-contact`).

## Decisions

1. **`WhatsAppLinkBuilder` (componente en `co.brandon.bolsatrabajo.contact`)** recibe teléfono y título de la oferta y devuelve la URL. Se separa del servicio de postulaciones para que `add-service-offer-contact` lo reutilice. Alternativa: método estático en `JobApplicationService`; descartada por acoplar un canal a un solo caso de uso.
2. **Normalización:** quitar todo lo que no sea dígito; si el teléfono original empieza con `+`, o tiene más de 10 dígitos, se usa tal cual; si no, se antepone `APP_CONTACT_DEFAULT_COUNTRY_CODE`. Es una heurística para números nacionales colombianos de 10 dígitos; se documenta y se prueba. Alternativa: exigir `+` al registrar; descartada por romper cuentas y pruebas existentes.
3. **Mensaje:** plantilla `app.contact.whatsapp-message` con el marcador `{title}`, codificada con `UriUtils`/`URLEncoder` (espacios como `%20`). Un título con caracteres especiales no debe romper la URL.
4. **Respuesta:** `ApplicantContactResponse(String phone, String whatsappUrl)`. Cambio aditivo; el frontend existente que lee `phone` sigue funcionando.
5. **Correo por oferta:** columna `job_offers.contact_email varchar(254)` nullable (migración `V5`); `contactEmail` en los tres DTO. Validación de formato con `@Email` y `@Size(max = 254)` en `OfferRequest` (400 `VALIDATION_FAILED` con `details`), recortado y vacío → `null` como `address`.
6. **Solo `JOB`:** `OfferService.create/update` rechazan `contactEmail` en `SERVICE` con el nuevo `ErrorCode.CONTACT_EMAIL_NOT_ALLOWED` (400). La regla se evalúa junto a la validación de salario, después de la elegibilidad por tipo del change `clarify-publisher-eligibility`. Alternativa: ignorarlo en silencio; descartada porque oculta el error al cliente.
7. **Frontend:** `ApplicantContact` gana `whatsappUrl`; la tarjeta de postulación muestra el teléfono y un enlace "Contactar por WhatsApp" (`target="_blank"`, `rel="noopener noreferrer"`). El formulario de publicación muestra el campo de correo solo con tipo `JOB`. El detalle muestra el correo como `mailto:` cuando existe.
8. **Endpoints:** sin colecciones nuevas, sin cambios de orden ni sort; los listados existentes solo ganan un campo. No hay consultas con parámetros opcionales nuevos.

## Cumplimiento

- Contrato de la API: `GET /applications/{id}/contact`, `POST /offers` y `PATCH /offers/{id}` siguen devolviendo `ApiResponse<T>`; el error nuevo es un `ApiException` con constante de `ErrorCode`, documentado en `docs/api.md` y cubierto por `ErrorCatalogDocTest`.
- Un archivo de pruebas por cada archivo de lógica nueva: `WhatsAppLinkBuilderTest`, y se amplían `JobApplicationServiceTest`, `OfferServiceTest` y los contratos de postulaciones y ofertas.
- Frontend: `docs/frontend_conventions.md`; el sobre solo se lee en `ApiHttpService` y el interceptor.
- Migración: Flyway `V5`, según `docs/database-migrations.md`.
- Specs: `contact-channel` (nuevo), `job-applications` y `job-offers` (modificados).

## Risks / Trade-offs

- [El correo es público para cualquier visitante y puede ser raspado] → La empresa lo publica voluntariamente; el campo es opcional y se advierte en el formulario.
- [La heurística de 10 dígitos no cubre números nacionales de otros países] → El indicativo es configurable por despliegue y el contexto es Colombia; los números con `+` no se tocan.
- [Una oferta `JOB` con correo cuya empresa pierde el rol] → Sin cambios aquí; la revocación es el change `add-company-verification-revocation`.

## Migration Plan

1. Desplegar el backend con la migración `V5` (columna nullable, sin datos que migrar).
2. Definir `APP_CONTACT_DEFAULT_COUNTRY_CODE` y `APP_CONTACT_WHATSAPP_MESSAGE` si se quiere cambiar los valores por defecto (`57` y la plantilla del proposal).
3. Desplegar el frontend. Reversión: la columna nueva es aditiva y puede quedar sin uso.
