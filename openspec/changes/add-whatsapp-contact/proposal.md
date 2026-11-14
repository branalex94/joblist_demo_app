# Proposal

## Why

El MVP define WhatsApp como canal de contacto (sección 5, RF-019), pero no existe ningún enlace ni botón de WhatsApp en la plataforma. Hoy la única vía de contacto es que una empresa verificada consulte el teléfono de un postulante; el paso "contacta con la otra parte" del flujo principal queda incompleto.

## Decisiones confirmadas

- El canal es un enlace `wa.me` (sin WhatsApp Business API por ahora).
- La comunicación por WhatsApp en postulaciones es **solo de la empresa hacia el postulante**. El postulante no ve el celular de la empresa.
- Para que el postulante pueda escribir a la empresa, la empresa puede publicar un **correo empresarial opcional** en sus ofertas.

## What Changes

- Exponer un enlace de WhatsApp (`https://wa.me/<numero>?text=<mensaje>`) generado a partir del teléfono en formato internacional, solo donde el contacto ya está autorizado: contacto del postulante para la empresa verificada dueña de la oferta.
- Agregar un botón "Contactar por WhatsApp" en la vista de postulaciones recibidas, con mensaje prellenado que identifique la oferta.
- Normalizar el teléfono a dígitos E.164 sin `+`; si el número no trae indicativo, aplicar el indicativo por defecto configurado.
- Agregar un campo opcional `contactEmail` a las ofertas de empresas verificadas, visible en el detalle de la oferta.
- La autorización sigue en el backend: el enlace solo se entrega en las mismas condiciones en que hoy se entrega el teléfono.

## Capabilities

### New Capabilities

- `contact-channel`: generación del enlace de contacto por WhatsApp, correo empresarial y reglas de cuándo se entrega cada uno.

### Modified Capabilities

- `job-applications`: la respuesta de contacto del postulante incluye el enlace de WhatsApp además del teléfono.
- `job-offers`: correo empresarial opcional en ofertas de empresas verificadas.

> Nota: estas capacidades viven aún en el change `initial-project-setup`; debe archivarse antes para que las deltas apliquen sobre `openspec/specs/`.

## Impact

- Backend: `ApplicantContactResponse`, `JobApplicationService.applicantContact`, `JobOffer`/`OfferRequest`/`PublicOfferResponse` (`contactEmail`).
- Frontend: `employer-applications-page`, `applications-api.service.ts`, `publish-offer-page`, `offer-detail-page`.
- Sin dependencias externas.

## Configuración para producción

| Variable | Ejemplo | Uso |
|---|---|---|
| `APP_CONTACT_DEFAULT_COUNTRY_CODE` | `57` | Indicativo cuando el teléfono no lo trae (el registro acepta `+?[1-9]\d{7,14}`) |
| `APP_CONTACT_WHATSAPP_MESSAGE` | `Hola, te contacto por la oferta "{title}" de Bolsa de trabajo Pto Asís` | Plantilla del mensaje prellenado |

Con `wa.me` **no se necesita API key ni número propio de la plataforma**: el enlace abre el chat con el número del usuario.

## Pendientes

- Ver `docs/TODO.md`: ¿el correo empresarial se define por oferta o una sola vez en una página/perfil público de empresa (que hoy no existe)?
