# Design

## Context

- `ReportService.submit` cuenta los reportes `OPEN` de la oferta (`countByTargetTypeAndTargetIdAndStatus`) y, con `>= 10` (constante `REVIEW_THRESHOLD`), llama `offer.flagForReview(now)`, que solo pone `flaggedForReview = true`. Nada más lee ese campo. La cola agrupada (`reviewQueue`) repite la constante para `reviewRequired`.
- Un reporte abierto por persona y objetivo está garantizado por `currentDeduplicationKey` (se anula al resolver), así que «reportes abiertos» y «personas distintas con un reporte abierto» son lo mismo.
- Toda decisión de moderación sobre una oferta pasa por `ModerationService.moderateOffer(actor, offerId, action, reason)`: lo usan `PATCH /admin/offers/{id}/moderation`, `PATCH /admin/offers/{id}/review` (que traduce a `APPROVE` o `REJECT`) y la resolución de un reporte con acción (`resolveReport` → `applyAction`). `OfferService.review` ya no lo llama ningún endpoint.
- `moderateOffer` valida con `JobOffer.moderate`, cierra postulaciones si es `CLOSE`, registra la acción y avisa al autor. `resolveReport` resuelve primero el reporte elegido y luego aplica la acción.
- `JobOffer` tiene `version` (bloqueo optimista) y el repositorio de cuentas ya usa un bloqueo de escritura (`findAllByRoleAndStatusForUpdate`) como precedente.
- Motivación y alcance: ver `proposal.md`. Requisitos: ver `specs/`.

## Goals / Non-Goals

**Goals:**
- Que alcanzar el umbral tenga el efecto que promete el documento: la oferta sale de la vista pública y entra en la cola de moderación.
- Que una decisión sobre una oferta deje sus reportes resueltos, sea cual sea la pantalla desde la que se tomó.
- Que el umbral sea uno solo, configurable, y lo usen el envío a revisión y la cola.

**Non-Goals:**
- Sanciones al autor o a quienes reportan, o contar «reportantes confiables» (eso es `add-automatic-temporary-suspension`).
- Que el autor apele el envío a revisión (la oferta vuelve cuando un moderador la aprueba).
- Filtrar `GET /admin/reports` por oferta (el enlace «Ver reportes» abre la lista completa por ahora).
- Cascada al cerrar el autor su propia oferta (`POST /offers/{id}/close`): sus reportes quedan abiertos para que un moderador los descarte.
- Cascada para reportes de cuentas.

## Decisions

**1. Un umbral configurable leído por quien lo usa.** `app.moderation.offer-report-threshold=${APP_MODERATION_OFFER_REPORT_THRESHOLD:3}` se inyecta con `@Value` en `ReportService` (constructor) y reemplaza la constante en ambos usos. Un valor menor que 1 hace fallar el arranque con un mensaje claro (`@Min` sobre una `@ConfigurationProperties` o una comprobación en el constructor), porque con 0 todas las ofertas pasarían a revisión.
- *Alternativa: dejar 10 y una constante.* No sirve a un piloto cerrado, que es lo que pide el equipo.

**2. El efecto es del dominio: `JobOffer.sendToReview(reason, now)`.** Solo vale desde `ACTIVE`: pone `PENDING_REVIEW`, `flaggedForReview = true` y `reviewReason`, y devuelve si hizo el cambio. `flagForReview` queda sin uso y se reemplaza. `moderate`, `approve` y `reject` ponen `flaggedForReview = false`, de modo que cualquier decisión limpia la marca. `update` (edición del autor) no la toca: la oferta sigue reportada hasta que un moderador decida.

**3. Cruzar el umbral se serializa con un bloqueo de escritura.** Tras guardar el reporte, si `openReports >= threshold` y la oferta es candidata, `ReportService` relee la oferta con `findByIdForUpdate` (`@Lock(PESSIMISTIC_WRITE)`), vuelve a comprobar que sigue `ACTIVE` y llama `sendToReview`. El bloqueo se pide solo al cruzar el umbral, no en cada reporte. Dos reportes simultáneos entonces producen un solo envío, un solo registro y un solo aviso, y no un conflicto del bloqueo optimista por `version`.
- *Alternativa: confiar en `@Version`.* El segundo reporte fallaría al confirmar la transacción con un error inesperado (`500`) en lugar de un resultado válido.

**4. Registro y aviso con el patrón existente.** `ModerationAction("SYSTEM", "OFFER", id, "SENT_TO_REVIEW", reason, now)` y `ModerationNotice(author, "OFFER", id, "SENT_TO_REVIEW", reason, now)`, igual que la suspensión automática por reincidencia. El motivo es un texto fijo con el número de reportes («La oferta recibió N reportes de personas distintas y está en revisión»); no incluye identidades ni las explicaciones. El mismo texto es el `reviewReason` que ve el autor.

**5. La cascada vive en un componente y se llama desde `moderateOffer`.** Un `OfferReportsCascade` (en `moderation/application`) recibe `actor`, el id de la oferta, la acción y el motivo; consulta los reportes abiertos de esa oferta, y por cada uno llama `report.resolve(status, actor, reason, now)`, registra `REPORT` + `RESOLVE`/`DISMISS` y avisa a quien reportó, exactamente lo que hace hoy `resolveReport`. La tabla de estados es: `REJECT` y `HIDE` → `RESOLVED`; `APPROVE` y `RESTORE` → `DISMISSED`; `CLOSE` → `DISMISSED` con el motivo «La oferta se cerró. » antepuesto. Se llama al final de `moderateOffer`, después de que `JobOffer.moderate` validó, así que una decisión rechazada (`OFFER_STATE_INVALID`) no toca reportes; todo ocurre en la transacción de `moderateOffer`.
- Como `resolveReport` resuelve primero el reporte elegido y luego llama `moderateOffer`, la consulta de reportes abiertos ya no lo incluye (el flush previo a la consulta lo deja `RESOLVED`); el elegido conserva su propio aviso y los demás reciben el suyo. No se duplica nada.
- Descartar un reporte (`DISMISS` sin acción) no llama a `moderateOffer`, así que no cascada: descartar un reporte no juzga la oferta.
- *Alternativa: cascada solo desde el panel de ofertas.* Obligaría al moderador a cerrar a mano los demás reportes de una oferta que él mismo ocultó desde un reporte. Descartada por el equipo.
- *Alternativa: un evento de dominio de Spring.* Para una sola llamada es más indirección que beneficio.

**6. `reportedForReview` en `OfferResponse`.** Es un campo más de la respuesta que ya comparten el autor y los moderadores (`flaggedForReview` del dominio). El panel de moderación y `/my-offers` lo reciben sin un endpoint nuevo. El autor ya sabe que su oferta está en revisión por el aviso y el motivo; no se le revela nada más.

**7. Marca en el panel.** `AdminOffer` gana `reportedForReview`; la tarjeta muestra «Reportada» junto al estado y un enlace «Ver reportes» (`/admin/reports`). Filtrar los reportes por oferta queda para otro paso (un parámetro opcional con la regla de nulos de PostgreSQL). La marca desaparece al decidir porque la respuesta actualizada de la acción trae `reportedForReview` falso.

**8. La cola agrupada lee el mismo umbral.** `reviewQueue` marca `reviewRequired` con `count >= threshold` para ofertas; para cuentas conserva `false`.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API (`api-contract`) | Un campo booleano nuevo en `OfferResponse`; sobre, página, orden y lista blanca de `sort` sin cambios. `POST /reports` conserva su respuesta `201` |
| Errores con `ErrorCode` | No hay códigos nuevos: la decisión que falla sigue siendo `OFFER_STATE_INVALID` y la oferta no pública, `OFFER_NOT_FOUND` |
| Una prueba por archivo de lógica | `JobOffer.sendToReview`, `OfferReportsCascade` y `ReportService` tienen la suya; la cascada y el envío, además, una de contrato contra PostgreSQL real |
| Consultas con parámetros opcionales | Ninguna consulta nueva los usa; la de reportes abiertos y la de bloqueo reciben ids y estado obligatorios |
| Estados de carga y formularios (`frontend_conventions.md`, 12 y 13) | El panel no agrega llamadas ni formularios: la marca sale de datos ya cargados |
| Formato de HTML y CSS | Prettier sobre los archivos tocados (`npm run format`) |
| Documentación | `docs/api.md`, `docs/deploy-render.md` y `scripts/e2e-api.ps1` se alinean en el mismo change |

**Endpoints modificados** (ninguno es nuevo)
- `POST /api/reports`: `ApiResponse<ReportResponse>`, `201`; errores sin cambios. Efecto nuevo: puede pasar la oferta reportada a `PENDING_REVIEW`.
- `GET /api/admin/offers`: `ApiResponse<Page<OfferResponse>>`, orden `createdAt` y lista blanca sin cambios; `OfferResponse` gana `reportedForReview`. Errores: `401`, `403 ACCESS_DENIED`, `400 INVALID_PARAMETER`.
- `GET /api/offers/mine`, `POST /api/offers`, `PATCH /api/offers/{offerId}`: mismo `OfferResponse` con `reportedForReview`.
- `PATCH /api/admin/offers/{offerId}/moderation` y `/review`: `ApiResponse<OfferResponse>`, `200`; cascada de reportes como efecto. Errores sin cambios: `409 OFFER_STATE_INVALID`, `404 OFFER_NOT_FOUND`, `400 REASON_REQUIRED` o `REJECTION_REASON_REQUIRED`, `401`, `403`.
- `PATCH /api/admin/reports/{id}/resolution` con acción sobre una oferta: cascada además de la acción.
- `GET /api/admin/reports/queue`: misma forma; `reviewRequired` usa el umbral configurado.

## Risks / Trade-offs

- **[Cuentas coordinadas pueden sacar del aire una oferta ajena]** con un umbral de 3, tres cuentas verificadas bastan → es una revisión, no una sanción: un moderador la restaura y los reportes se descartan; solo cuentan cuentas activas y verificadas. Subir el umbral es un cambio de configuración.
- **[Ciclo de revisión repetido]** tras aprobar, los reportes se descartan y esas personas pueden reportar de nuevo → se acepta; si ocurre, un moderador lo ve en el historial.
- **[Muchos reportes, muchos avisos]** una oferta con 30 reportes genera 30 avisos y 30 registros al decidir → se acepta: cada persona recibe el resultado de su reporte y cada uno queda auditado.
- **[El autor cierra su oferta reportada]** sus reportes quedan abiertos → los descarta un moderador (fuera de alcance, ver Non-Goals).
- **[Tarjetas «Reportada» sin filtro por oferta]** el enlace abre todos los reportes abiertos → es una primera versión; el filtro por oferta queda anotado en `docs/TODO.md`.
- **[Cambio de comportamiento de resolver con acción]** ahora también resuelve los demás reportes de la oferta (antes, solo el elegido) → es la decisión del equipo; `docs/api.md` y el spec de `moderation` lo reflejan.
- **[Aviso de una acción nueva]** `SENT_TO_REVIEW` no tiene rótulo en las pantallas de avisos e historial que todavía no existen (`add-moderation-notices-ui`, `add-admin-moderation-history-ui`) → se anota al archivar.

## Migration Plan

1. Definir `APP_MODERATION_OFFER_REPORT_THRESHOLD` en el entorno (opcional; por defecto 3) y desplegar backend y frontend juntos. No hay migraciones: `flagged_for_review` ya existe.
2. Las ofertas que ya tengan `flagged_for_review = true` por el comportamiento anterior siguen `ACTIVE`; no se reprocesan (no hay ofertas reales en el piloto).
3. Rollback: volver al despliegue anterior. Las ofertas enviadas a revisión quedan `PENDING_REVIEW` y un moderador las aprueba desde el panel.
