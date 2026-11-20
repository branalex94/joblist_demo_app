# Proposal

## Why

El MVP exige que las ofertas de prestación de servicios tengan número de contacto (sección 5), pero hoy una oferta tipo `SERVICE` no expone ninguna vía de contacto. La única ruta es la postulación, que solo revela el teléfono del postulante a una empresa verificada, así que nadie puede contactar a quien ofrece el servicio.

## Decisiones confirmadas

- El número de contacto es el **celular verificado de la cuenta** del autor (no un campo libre por oferta).
- Solo se expone a usuarios **registrados y verificados**.
- **Límite diario anti-raspado:** hasta 30 ofertas distintas por cuenta en una ventana móvil de 24 h, configurable con `APP_CONTACT_REVEAL_DAILY_LIMIT` (se adopta la recomendación de `docs/TODO.md`; si se quiere otro valor, se cambia en la configuración sin tocar el código).

## What Changes

- Exponer el celular del autor de una oferta `SERVICE` activa, con botón de WhatsApp (`wa.me`), solo a usuarios autenticados, activos y con teléfono verificado.
- Mantener oculto el contacto para visitantes no autenticados o sin verificar (sección 6), con el mensaje "inicia sesión y verifica tu cuenta para ver el contacto".
- Entregar el contacto mediante un endpoint autenticado dedicado (no en `PublicOfferResponse`) y registrar quién lo consultó, cuándo y de qué oferta.
- Limitar las consultas por cuenta (429 `CONTACT_REVEAL_LIMIT`); repetir una oferta ya revelada en la ventana no consume cupo.
- Rechazar con códigos propios el contacto de una oferta `JOB` (409) y el del propio autor (409).

## Capabilities

### New Capabilities

Ninguna (reutiliza `contact-channel` de `add-whatsapp-contact`).

### Modified Capabilities

- `job-offers`: las ofertas de servicio exponen el contacto del autor a usuarios verificados mediante `GET /offers/{offerId}/contact`, nunca en las respuestas públicas, y el detalle de la oferta lo muestra.
- `contact-channel`: regla de entrega para ofertas de servicio, registro de consultas y límite diario.

## Estándares aplicables

- **Contrato de la API** (spec `api-contract` y `openspec/config.yaml`): el endpoint nuevo cumple el contrato y no lo modifica.
- **Convenciones de frontend** (`docs/frontend_conventions.md`) y patrón de revelación de contacto de `GET /applications/{applicationId}/contact`.
- **Migraciones** (`docs/database-migrations.md`): una migración `V6`.
- Este change no define ni modifica ningún estándar.

## Endpoints

- **Nuevo:** `GET /api/offers/{offerId}/contact`, `ApiResponse<OfferContactResponse>` (`{ phone, whatsappUrl }`). Requiere sesión. Errores: `401` `UNAUTHENTICATED`, `403` `VERIFIED_ACCOUNT_REQUIRED`, `404` `OFFER_NOT_FOUND`, `409` `OFFER_CONTACT_NOT_AVAILABLE` y `CANNOT_CONTACT_OWN_OFFER`, `429` `CONTACT_REVEAL_LIMIT`, `400` `INVALID_PARAMETER`. Cumple el contrato de la API (errores y respuestas).
- **Sin cambios:** `GET /api/offers` y `GET /api/offers/{offerId}` siguen sin teléfono ni enlace.

## Impact

- Backend: `OfferController` (endpoint), servicio nuevo de contacto de ofertas, entidad y repositorio del registro de consultas, migración `V6`, tres `ErrorCode` nuevos y la propiedad `app.contact.reveal-daily-limit`. `WebSecurityConfig` no cambia: la ruta ya cae en `/api/**` autenticado, y una prueba lo fija.
- Frontend: `offer-detail-page` (botón «Ver contacto», mensaje para visitantes, errores) y `offers-api.service.ts` (`OfferContact` y `contact`), con sus specs.
- `docs/api.md` (endpoint y tres filas del catálogo de errores), `docs/deploy-render.md` (variable nueva), `scripts/e2e-api.ps1` (consulta de contacto, 401 de visitante y 409 de empleo), `docs/TODO.md` y `docs/orden-de-implementacion.md`.
- Sin impacto en `job-applications`: el contacto del postulante hacia la empresa no cambia.

## Configuración para producción

Las variables de `add-whatsapp-contact` (`APP_CONTACT_DEFAULT_COUNTRY_CODE`, `APP_CONTACT_WHATSAPP_MESSAGE`) más `APP_CONTACT_REVEAL_DAILY_LIMIT` (30 por defecto).

## Fuera de alcance

- Un contacto distinto del celular de la cuenta, o un campo de contacto por oferta.
- Cambiar las postulaciones a ofertas `SERVICE` o quitar «Postularme» del detalle.
- Pantalla de administración del registro de consultas.
- Control por IP o contra raspado con muchas cuentas.

## Pendientes

Ninguno que bloquee la implementación.
