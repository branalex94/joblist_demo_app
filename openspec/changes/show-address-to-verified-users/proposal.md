# Proposal

## Why

El documento se contradice sobre la dirección: la sección 6 la oculta a no registrados (sugiere que los verificados la ven), la 8I prohíbe mostrar la "dirección exacta" y RF-010 pide no exigirla. Hoy el campo `address` es texto libre, solo lo ven el autor y los administradores, y nada impide que una persona escriba su dirección exacta.

## Decisiones confirmadas

- Para **personas** (ofertas de servicios), la ubicación es una **referencia general** (barrio, sector o vereda), nunca una dirección exacta. Prima la protección de datos y la privacidad.
- Para **empresas verificadas**, la dirección puede ser exacta, porque es información pública.

## What Changes

- Separar el concepto en el modelo y la UI:
  - `locationReference` (barrio/sector/vereda) para cualquier oferta.
  - `businessAddress` (dirección exacta) solo para ofertas de empresas verificadas.
- En el formulario de personas, pedir solo la referencia general, con un texto de ayuda que advierta no escribir la dirección exacta.
- Mostrar la dirección de la empresa en el detalle de la oferta.
- Mostrar la referencia general de personas según la regla de visibilidad que se confirme (ver pendientes).
- Migrar los valores existentes de `address` a `locationReference`.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: ubicación por referencia general y dirección pública de empresas.

## Impact

- Backend: `JobOffer`, `OfferRequest`, `OfferResponse`, `PublicOfferResponse`, `OfferService`.
- Frontend: `publish-offer-page`, `offer-detail-page`, `offers-page`.
- Datos: migración de `address`.

## Configuración para producción

- Script de migración de `address` a `locationReference` antes del despliegue.

## Pendientes

- Ver `docs/TODO.md`: si la referencia general de personas es pública o solo para usuarios verificados, si la dirección de la empresa es visible también para anónimos, y si se quiere validar de forma heurística que la referencia no sea una dirección exacta (ej. rechazar "Calle 10 # 5-23").
