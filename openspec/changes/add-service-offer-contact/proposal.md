# Proposal

## Why

El MVP exige que las ofertas de prestación de servicios tengan número de contacto (sección 5), pero hoy una oferta tipo `SERVICE` no expone ninguna vía de contacto. La única ruta es la postulación, que solo revela el teléfono del postulante a una empresa verificada, así que nadie puede contactar a quien ofrece el servicio.

## Decisiones confirmadas

- El número de contacto es el **celular verificado de la cuenta** del autor (no un campo libre por oferta).
- Solo se expone a usuarios **registrados y verificados**.

## What Changes

- Exponer el celular del autor de una oferta `SERVICE` activa, con botón de WhatsApp (`wa.me`), solo a usuarios autenticados, activos y con teléfono verificado.
- Mantener oculto el contacto para visitantes no autenticados o sin verificar (sección 6), con el mensaje "inicia sesión y verifica tu cuenta para ver el contacto".
- Entregar el contacto mediante un endpoint autenticado dedicado (no en `PublicOfferResponse`) y registrar quién lo consultó.

## Capabilities

### New Capabilities

Ninguna (reutiliza `contact-channel` de `add-whatsapp-contact`).

### Modified Capabilities

- `job-offers`: las ofertas de servicio exponen el contacto del autor a usuarios verificados.
- `contact-channel`: regla de entrega para ofertas de servicio.

> Depende de `add-whatsapp-contact` y de archivar `initial-project-setup`.

## Impact

- Backend: `OfferController`/`OfferService` (endpoint de contacto), tabla de registro de consultas de contacto, `WebSecurityConfig`.
- Frontend: `offer-detail-page`, `offers-api.service.ts`.

## Configuración para producción

Las variables de `add-whatsapp-contact`. Si se aprueba el límite anti-scraping: `APP_CONTACT_REVEAL_DAILY_LIMIT` (ver `docs/TODO.md`).

## Pendientes

- Ver `docs/TODO.md`: límite diario de contactos revelados.
