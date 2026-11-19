# Proposal

## Why

El MVP define WhatsApp como canal de contacto (sección 5, RF-019), pero no existe ningún enlace ni botón de WhatsApp en la plataforma. Hoy la única vía de contacto es que una empresa verificada consulte el teléfono de un postulante; el paso "contacta con la otra parte" del flujo principal queda incompleto.

## Decisiones confirmadas

- El canal es un enlace `wa.me` (sin WhatsApp Business API por ahora).
- La comunicación por WhatsApp en postulaciones es **solo de la empresa hacia el postulante**. El postulante no ve el celular de la empresa.
- Para que el postulante pueda escribir a la empresa, la empresa puede publicar un **correo empresarial opcional** en sus ofertas.
- **El correo empresarial se define en cada oferta** (`contactEmail`), no en un perfil de empresa: ese perfil no existe y crearlo sería otro change.

## Supuestos

- Solo las ofertas `JOB` admiten `contactEmail`; las de tipo `SERVICE` lo rechazan con 400. Las `JOB` ya exigen el rol `EMPLOYER` (change `clarify-publisher-eligibility`, archivado).
- El correo se muestra en el detalle público de la oferta (y en la búsqueda pública, que comparte el DTO), es decir, a cualquier visitante: la empresa lo escribe para ser contactada.
- Un teléfono guardado sin `+` y de 10 dígitos se toma como nacional y recibe el indicativo por defecto; con `+`, o con más de 10 dígitos, se usa tal cual.
- Cambiar o quitar `contactEmail` al editar la oferta sigue las reglas de edición actuales (vuelve a revisión si estaba activa).

## What Changes

- `GET /applications/{applicationId}/contact` devuelve además `whatsappUrl` (`https://wa.me/<numero>?text=<mensaje>`), generado a partir del teléfono en dígitos E.164 sin `+`. Se entrega en las mismas condiciones en que hoy se entrega el teléfono: la autorización no cambia.
- Normalizar el teléfono; si no trae indicativo, aplicar el indicativo por defecto configurado. El mensaje prellenado sale de una plantilla configurable que identifica la oferta.
- Botón "Contactar por WhatsApp" en la vista de postulaciones recibidas, junto al teléfono revelado.
- Campo opcional `contactEmail` en `OfferRequest`, `OfferResponse` y `PublicOfferResponse`; el formulario de publicación lo ofrece para ofertas de empleo y el detalle de la oferta lo muestra como enlace `mailto:`.
- Migración `V5` con la columna `contact_email` en las ofertas.

## Capabilities

### New Capabilities

- `contact-channel`: generación del enlace de contacto por WhatsApp (normalización del teléfono, mensaje prellenado) y reglas de cuándo se entrega cada canal.

### Modified Capabilities

- `job-applications`: la respuesta de contacto del postulante incluye el enlace de WhatsApp además del teléfono.
- `job-offers`: correo empresarial opcional en las ofertas de empleo.

## Estándares

- Aplican el contrato de la API (spec `api-contract`), `docs/frontend_conventions.md` y los patrones de errores (`ApiException` con `ErrorCode`). El change no define ni modifica ningún estándar.

## Endpoints

| Endpoint | Cambio | Contrato |
|---|---|---|
| `GET /applications/{applicationId}/contact` | `data` pasa de `{ phone }` a `{ phone, whatsappUrl }` (aditivo) | `ApiResponse<ApplicantContactResponse>`; errores 401, 403 `VERIFIED_COMPANY_REQUIRED`, 404 `APPLICATION_NOT_FOUND`, 400 `INVALID_PARAMETER` |
| `POST /offers`, `PATCH /offers/{offerId}` | Aceptan `contactEmail` opcional; nuevo error 400 `CONTACT_EMAIL_NOT_ALLOWED` para `SERVICE` | `ApiResponse<OfferResponse>` |
| `GET /offers`, `GET /offers/{offerId}`, `GET /offers/mine` | Las respuestas incluyen `contactEmail` (`null` si no hay) | Sin cambios de orden, paginación ni sort |

Todos cumplen el contrato de errores y respuestas de la API.

## Impact

- Backend: `ApplicantContactResponse`, `JobApplicationService.applicantContact`, un componente nuevo que arma el enlace, `JobOffer`/`OfferRequest`/`OfferResponse`/`PublicOfferResponse`/`OfferService`, `ErrorCode`, `application.properties`, migración `V5`.
- Frontend: `employer-applications-page`, `applications-api.service.ts`, `offers-api.service.ts`, `publish-offer-page`, `offer-detail-page`.
- Documentación y scripts: `docs/api.md`, `docs/deploy-render.md`, `scripts/e2e-api.ps1` (sí los afecta).
- Sin dependencias externas.

## Configuración para producción

| Variable | Ejemplo | Uso |
|---|---|---|
| `APP_CONTACT_DEFAULT_COUNTRY_CODE` | `57` | Indicativo cuando el teléfono no lo trae (el registro acepta `+?[1-9]\d{7,14}`) |
| `APP_CONTACT_WHATSAPP_MESSAGE` | `Hola, te contacto por la oferta "{title}" de Bolsa de trabajo Pto Asís` | Plantilla del mensaje prellenado |

Con `wa.me` **no se necesita API key ni número propio de la plataforma**: el enlace abre el chat con el número del usuario.

## Dependencias

- Ninguna dura. `add-service-offer-contact` depende de este change porque reutiliza `contact-channel`.
