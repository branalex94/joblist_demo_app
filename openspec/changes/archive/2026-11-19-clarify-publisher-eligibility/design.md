# Design

## Context

- `OfferService.create` solo valida `UserAccount.canPublishOffers()` (cuenta activa, teléfono verificado, términos, perfil); `update` no valida la elegibilidad. Ninguno mira `OfferType`.
- El rol `EMPLOYER` se otorga y revoca desde `CompanyVerificationService` (al aprobar o revocar una verificación) y vive en `UserAccount.getRoles()`. `GET /me` ya expone `roles`; el frontend lo lee en `admin.guard`.
- `JobApplicationService.applicantContact` consulta `companyVerifications` en lugar del rol; este change no lo toca.
- La pantalla `publish-offer-page` siempre muestra ambos tipos y usa `JOB` por defecto.
- Ver proposal.md para decisiones de producto (RUT como NIT, sin transición, revocación fuera de alcance).

## Goals / Non-Goals

**Goals:**
- Una sola regla de elegibilidad por tipo, aplicada en el servicio de ofertas para crear y editar.
- El frontend refleja la regla sin duplicarla como fuente de verdad: el backend decide.

**Non-Goals:**
- Cambiar la verificación de empresa, la revocación o `applicantContact`.
- Migrar o reclasificar ofertas existentes.

## Decisions

1. **Fuente de verdad: el rol `EMPLOYER`**, no la tabla de verificaciones. Es lo que ya otorga y quita la verificación, `GET /me` lo expone y evita una consulta extra. Alternativa: consultar `companyVerifications` como `applicantContact`; descartada por duplicar la consulta y porque el rol es el estado vigente tras una futura revocación.
2. **Regla en el dominio:** `UserAccount.canPublish(OfferType)` (o método equivalente) compone `canPublishOffers()` con el rol para `JOB`. `OfferService` distingue dos errores: `ACCOUNT_NOT_ELIGIBLE_TO_PUBLISH` si falla lo general (se evalúa primero) y el nuevo `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` (403) si falla solo el rol para `JOB`. Reutilizar `VERIFIED_COMPANY_REQUIRED` se descartó: su mensaje habla de ver el contacto del postulante.
3. **`update` aplica la misma regla** sobre el tipo solicitado, para cerrar el atajo de crear un `SERVICE` y cambiarlo a `JOB`. La elegibilidad general no se exige hoy en `update` y no se agrega aquí (cambio de comportamiento fuera de alcance); solo se agrega la regla del tipo `JOB`. `close` no cambia.
4. **Frontend:** `publish-offer-page` lee `roles` de `GET /me` (servicio de cuenta existente). Sin `EMPLOYER`, el selector de tipo se limita a Servicio (valor inicial `SERVICE`) y se muestra el enlace a `/company-verification`. Si el backend responde el nuevo code, se muestra el mensaje con el mismo enlace.
5. **Endpoints afectados:** `POST /offers` y `PATCH /offers/{id}`; sin cambios de ruta, DTO, orden ni paginación. Ningún endpoint nuevo ni colección; no hay consultas con parámetros opcionales.

## Cumplimiento

- Contrato de API: ambos endpoints siguen devolviendo `ApiResponse<OfferResponse>`; el error nuevo es un `ApiException` con constante de `ErrorCode` (403), documentado en `docs/api.md` y cubierto por `ErrorCatalogDocTest`.
- Pruebas: la regla de dominio tiene prueba propia y `OfferServiceTest` cubre el servicio; `OffersContractTest` verifica la forma del 403.
- Frontend: sigue `docs/frontend_conventions.md`; el sobre solo se lee en `ApiHttpService` y el interceptor.
- Specs: `job-offers` modificado (ver specs/); `scripts/e2e-api.ps1` se alinea porque hoy publica un `JOB` con una cuenta sin rol.

## Risks / Trade-offs

- [El `PATCH` de una oferta `JOB` existente falla si el autor perdió el rol] → Aceptado: coincide con "solo empresas verificadas"; la revocación se define en `add-company-verification-revocation`.
- [La UI y el backend pueden desalinearse si el rol cambia con la pantalla abierta] → El backend decide y el frontend maneja el 403.
- [Quien no tiene NIT ni RUT no publica vacantes] → Decisión de producto ya confirmada.
