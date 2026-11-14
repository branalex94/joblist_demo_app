# Proposal

## Why

La sección 7 exige que cada publicación muestre el "estado de verificación de usuario (empresa, trabajador)". `PublicOfferResponse` no incluye ese dato y la UI no lo muestra.

## What Changes

- Incluir en la respuesta pública de ofertas indicadores del autor: empresa verificada y teléfono verificado.
- Mostrar una insignia ("Empresa verificada" / "Usuario verificado") en el listado y en el detalle de ofertas.
- No exponer datos de la verificación (NIT, documentos) en la respuesta pública (sección 8I).

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: la consulta pública incluye el estado de verificación del autor.

## Impact

- Backend: `PublicOfferResponse`, `OfferService.publicResponse`, consulta que cargue los roles del autor.
- Frontend: `offers-page`, `offer-detail-page`, componente `badge`.

## Configuración para producción

No requiere.

## Dudas abiertas

1. ¿Mostrar el nombre de la empresa verificada (`companyName`) en lugar del nombre de la persona? Según la sección 6 es información de conocimiento público.
