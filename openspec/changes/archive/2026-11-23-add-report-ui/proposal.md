# Proposal

## Why

RF-024 y RF-025 piden que las personas reporten publicaciones y usuarios. El backend ya lo soporta (`POST /api/reports`, con categorías por tipo de objetivo desde `split-report-categories`) y el panel de moderación ya sabe resolverlos, pero ninguna pantalla ofrece un botón ni un formulario: nadie puede reportar. Además, las pantallas no conocen a quién reportar: la oferta pública solo trae `authorName` y la postulación de la empresa solo `applicantName`, sin el id de la cuenta.

## What Changes

- **Backend (ids):** `authorId` en la oferta pública (`GET /offers` y `GET /offers/{offerId}`) y `applicantId` en las postulaciones que ve la empresa (`GET /offers/{offerId}/applications` y la respuesta de `PATCH /applications/{applicationId}/status`). Sin teléfono ni dirección. Decidido con el equipo (opción A de exposición de ids).
- **Reportar desde la interfaz**, con un componente compartido `app-report-action`:
  - Detalle de oferta: «Reportar oferta» y «Reportar al autor».
  - Postulaciones recibidas: «Reportar» a cada postulante.
  - Mis postulaciones: «Reportar oferta» (lugar que el proposal original no tenía).
- **Quién la ve:** cuenta con sesión, activa y verificada, y que no sea la titular del objetivo. Con sesión sin verificar, el aviso «Verifica tu cuenta para reportar»; visitante, enlace para iniciar sesión. La cuenta se consulta una vez por pantalla.
- **Formulario inline** (no un diálogo): categorías de `REPORT_CATEGORIES_BY_TARGET` con sus rótulos, explicación de hasta 1000 caracteres con contador y obligatoria en «Otro (indicar)», errores de campo bajo su campo y error general junto al botón.
- **Resultado:** confirmación que menciona el aviso de resolución; `409 REPORT_ALREADY_OPEN` como aviso informativo («Ya reportaste esto y sigue en revisión»); mensajes para `403 VERIFIED_ACCOUNT_REQUIRED` y `400 CANNOT_REPORT_OWN_ACCOUNT`.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: escenarios de interfaz para ofrecer y enviar reportes.
- `job-offers`: `authorId` en la consulta pública de ofertas.
- `job-applications`: `applicantId` en las postulaciones de la empresa.

## Impact

- **Backend:** `PublicOfferResponse` y `EmployerApplicationResponse` (DTO, `OfferService.publicResponse`, `JobApplicationService.employerResponse`) y sus pruebas de servicio y de contrato. Sin migraciones.
- **Frontend:** nuevo `core/moderation/reports-api.service.ts`, un servicio de estado de la cuenta para reportar, el componente compartido `shared/ui/report-action`, y las pantallas `offer-detail-page`, `employer-applications-page` y `my-applications-page`. `PublicOffer` gana `authorId` (`OwnOffer` ya lo tenía) y `EmployerApplication` gana `applicantId`.
- **Contrato de la API:** modifica las respuestas de `GET /offers`, `GET /offers/{offerId}`, `GET /offers/{offerId}/applications` y `PATCH /applications/{applicationId}/status` (un campo numérico nuevo en cada una, sin cambiar sobre, página, orden ni lista blanca de `sort`). `POST /reports` no cambia. Todos cumplen `ApiResponse<T>`.
- **Documentación y scripts:** `docs/api.md` (las cuatro respuestas) y `scripts/e2e-api.ps1` (ids y un reporte desde la oferta). `docs/orden-de-implementacion.md` y `docs/TODO.md` al archivar.
- **Estándares:** cumple el contrato de la API, `docs/frontend_conventions.md` (puntos 12 y 13: indicadores con `finalize()` y errores de campo bajo el campo) y la guía de formato de HTML y CSS. No define ni modifica estándares.
- **Privacidad:** el id de una cuenta pasa a ser visible en la oferta pública, también para visitantes. No revela contacto; `POST /reports` ya permitía comprobar a ojo si un id existe. Queda anotado en el diseño.
- **Otros changes:** reutiliza `core/moderation/report-labels.ts` de `split-report-categories`. `add-moderation-notices-ui` (#14) mostrará el aviso de resolución que esta pantalla promete. `localize-domain-labels` (#30) no se ve afectado.

## Configuración para producción

No requiere. Backend y frontend se despliegan juntos: el frontend nuevo espera `authorId` y `applicantId`.
