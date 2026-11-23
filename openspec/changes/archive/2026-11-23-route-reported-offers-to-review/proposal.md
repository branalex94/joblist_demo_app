# Proposal

## Why

La sección 6 del documento de producto dice que los reportes de personas distintas envían una publicación a revisión. Hoy el código solo marca `flaggedForReview` en la oferta al llegar a 10 reportes abiertos, y **ningún código lee ese campo**: la oferta sigue `ACTIVE`, sigue siendo pública y no aparece en la cola de moderación. La misma constante `10` está repetida en la cola agrupada de reportes (`reviewRequired`), que ninguna pantalla consume. Además, cuando un moderador decide sobre una oferta con reportes, esos reportes quedan abiertos para siempre salvo que se resuelvan uno por uno.

## What Changes

- **Umbral configurable** `APP_MODERATION_OFFER_REPORT_THRESHOLD`, con valor por defecto **3** (el documento dice 10; con un piloto cerrado y pocos usuarios 10 casi no se alcanza). Se actualiza el documento de producto para que coincida. Lo leen el envío a revisión y `reviewRequired` de la cola.
- **Envío a revisión por reportes:** al llegar al umbral de reportes abiertos de personas distintas, una oferta `ACTIVE` pasa a `PENDING_REVIEW` (deja de ser pública), queda marcada como reportada y con un `reviewReason` que lo explica sin identificar a nadie. Se registra con el actor `SYSTEM` (`SENT_TO_REVIEW`) y se avisa al autor. Una oferta que no está `ACTIVE` no cambia de estado.
- **Cascada de los reportes al decidir sobre una oferta**, por cualquier vía (panel de ofertas, `PATCH /admin/offers/{id}/review` y resolver un reporte con acción): rechazar u ocultar resuelve los reportes abiertos como válidos (`RESOLVED`), aprobar o restaurar los descarta (`DISMISSED`) y cerrar los descarta con un motivo propio. Cada persona que reportó recibe su aviso. Descartar un reporte sin acción no decide sobre la oferta y no cascada. Decidido con el equipo (opción «cascada siempre»), lo que cumple la mejora «resolver también los demás reportes» anotada en `split-report-categories` para las ofertas.
- **Interfaz:** la tarjeta de una oferta reportada en el panel de moderación muestra «Reportada» y un enlace «Ver reportes».
- **API:** las respuestas de ofertas que ven el autor y los moderadores ganan `reportedForReview`.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: umbral configurable, envío a revisión por reportes, cascada de los reportes, `reviewRequired` con el mismo umbral y marca «Reportada» en el panel.
- `job-offers`: `reportedForReview` en las respuestas, y que una oferta en revisión por reportes no sea pública ni admita postulaciones.

## Impact

- **Backend:** `ReportService.submit` y `reviewQueue` (leen el umbral configurado), `JobOffer` (`sendToReview`, y las decisiones limpian la marca), `JobOfferRepository` (consulta con bloqueo de escritura), `ModerationReportRepository` (reportes abiertos por oferta), un componente de cascada usado por `ModerationService.moderateOffer`, `OfferResponse` (`reportedForReview`) y sus pruebas. Sin migraciones: `flagged_for_review` ya existe en el esquema. `OfferService.review` ya no lo usa ningún endpoint (`PATCH /admin/offers/{id}/review` delega en `ModerationService.moderateOffer`), así que la cascada se engancha en `moderateOffer` y cubre las dos rutas; ese método huérfano no se toca.
- **Frontend:** `AdminOffer` (`reportedForReview`) y `admin-offers-page` (marca y enlace). El detalle de oferta y `/my-offers` no cambian: ya muestran el estado y el motivo.
- **Contrato de la API:** modifica las respuestas de `GET /admin/offers`, `GET /offers/mine`, `POST /offers`, `PATCH /offers/{id}` y `PATCH /admin/offers/{id}/review` y `/moderation` (un campo booleano nuevo en `OfferResponse`; sin cambiar sobre, página, orden ni lista blanca de `sort`). `POST /reports` conserva su forma, pero ahora una oferta puede pasar a `PENDING_REVIEW` como efecto. `GET /admin/reports/queue` conserva su forma.
- **Configuración y documentación:** nueva variable en `application.properties`, `docs/deploy-render.md` y `docs/api.md`; `scripts/e2e-api.ps1` (umbral y cascada); el documento de producto (umbral 3); `docs/orden-de-implementacion.md` y `docs/TODO.md` al archivar.
- **Estándares:** cumple el contrato de la API, `docs/frontend_conventions.md` y la guía de formato de HTML y CSS. No define ni modifica estándares.
- **Otros changes:** `add-moderation-notices-ui` (#14) debe poder mostrar la acción `SENT_TO_REVIEW`; `add-admin-moderation-history-ui` (#18) debe rotularla; `add-automatic-temporary-suspension` (#17) cuenta los reportes `RESOLVED`, que ahora también salen de la cascada; `add-user-warnings` (#15) no se ve afectado.

## Configuración para producción

| Variable | Valor inicial | Uso |
|---|---|---|
| `APP_MODERATION_OFFER_REPORT_THRESHOLD` | `3` | Personas distintas con un reporte abierto que envían una oferta `ACTIVE` a revisión (el documento de producto decía 10) |

Backend y frontend se despliegan juntos: el panel espera `reportedForReview`.
