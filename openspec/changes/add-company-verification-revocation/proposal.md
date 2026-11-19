# Proposal

## Why

Hoy una empresa verificada no puede perder el rol `EMPLOYER`. `CompanyVerificationService.review` solo actúa sobre solicitudes `PENDING`, así que no existe un camino de `VERIFIED` a revocado. Cuando `clarify-publisher-eligibility` exija `EMPLOYER` para publicar ofertas `JOB`, la plataforma necesitará poder retirar esa condición, por ejemplo si el NIT resulta falso.

## Decisiones confirmadas

- La revocación se define en este change, separado de `clarify-publisher-eligibility`.
- Va en su propia ola del documento de implementación.

## What Changes

- Agregar una acción de moderación para revocar la verificación de una empresa `VERIFIED`, con motivo obligatorio y registro de quién la hizo y cuándo.
- Al revocar, quitar el rol `EMPLOYER` de la cuenta.
- Definir qué pasa con las ofertas `JOB` activas de esa cuenta. Recomendación: pasarlas a `INACTIVE` y avisar al autor.
- Pantalla de moderación para revocar.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: estados de la verificación de empresa y su revocación.
- `job-offers`: efecto de la revocación sobre las ofertas `JOB` activas.

## Impact

- Backend: `CompanyVerificationService`, `CompanyVerificationStatus`, `OfferService`, endpoint administrativo.
- Frontend: `admin-company-verifications-page`.
- Depende de `clarify-publisher-eligibility`; conviene que el aviso al autor use `add-moderation-notices-ui`.

## Pendientes

- ¿La cuenta revocada puede volver a solicitar la verificación? Recomendación: sí, con una solicitud nueva.
- ¿Quién puede revocar: moderadores y administradores, o solo administradores?
