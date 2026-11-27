## Context

Motivación y alcance en `proposal.md`. Estado actual verificado en el código:

- `company_verifications` tiene una fila por cuenta (`findByAccount_Id`), con `status`, `review_reason`, `reviewed_at` y `reviewed_by`, y la restricción `company_verifications_status_check` solo admite `PENDING`, `VERIFIED` y `REJECTED`. `CompanyVerification` pasa a `VERIFIED` con `approve` y a `REJECTED` con `reject`, y `resubmit` la devuelve a `PENDING` (la usa `request` cuando la fila no está `PENDING` ni `VERIFIED`).
- `UserAccount.grantRole` y `revokeRole` ya existen; `review` los llama al aprobar y al rechazar.
- Publicar o editar una oferta `JOB` pasa por `requireEmployerForJob`, que lee `author.isEmployer()` de la cuenta cargada, no del token. Los roles del token solo se usan en rutas no administrativas, y ninguna ruta de ofertas ni de postulaciones se autoriza por `ROLE_EMPLOYER`.
- `contactAvailable` y el acceso al teléfono del postulante dependen de `CompanyVerificationStatus.VERIFIED` (`JobApplicationService.isVerifiedEmployer`).
- `OfferStatus.INACTIVE` existe, ningún flujo lleva a él, la oferta `INACTIVE` es editable y editarla la pasa a `PENDING_REVIEW` (`JobOffer.update`). Una oferta no `ACTIVE` no recibe postulaciones (`OFFER_NOT_AVAILABLE`) y el detalle público solo sirve las `ACTIVE`.
- La dependencia entre paquetes es de `moderation` hacia `auth` y `offers` (`ModerationService` ya importa ambos); `auth` no importa `moderation`. Los avisos (`ModerationNotice`) exigen un `targetType` del enum `ModerationTargetType` (`USER`, `OFFER`, `REPORT`, `APPEAL`).
- La pantalla `/admin/company-verifications` lista solo `GET /admin/company-verifications/pending`.

## Goals / Non-Goals

**Goals:** una revocación completa y atómica (estado, rol, ofertas, aviso e historial), reversible por la empresa volviendo a solicitar la verificación, y encontrable desde la pantalla de moderación.

**Non-Goals:** restaurar solas las ofertas, cerrarlas por plazo y cerrar las postulaciones abiertas (ver «Fuera de alcance» del proposal y `add-offer-lifecycle-expiration`).

## Decisions

### 1. Estado `REVOKED` en la misma fila

`CompanyVerificationStatus.REVOKED` y `CompanyVerification.revoke(reviewerId, reason, now)`, que solo vale desde `VERIFIED` y fija el estado, el motivo, quién y cuándo (reutiliza `review_reason`, `reviewed_by` y `reviewed_at`: el último estado es lo que se muestra, y la historia queda en `moderation_actions`). `request` ya trata como reenviable cualquier estado distinto de `PENDING` y `VERIFIED`, así que `REVOKED` se reenvía con `resubmit` sin cambiar `request`; `resubmit` ya limpia el motivo y el revisor.

*Alternativas descartadas:* borrar la fila (se pierde el rastro y el NIT anterior), una tabla de revocaciones aparte (un solo estado actual por cuenta basta, con el historial ya cubierto), o guardar `revoked_*` en columnas nuevas (se duplica lo que `reviewed_*` ya significa).

### 2. Migración `V10`: ampliar la restricción de estados

`V10__add_revoked_company_verification_status.sql` reemplaza `company_verifications_status_check` para admitir `REVOKED`. Es solo la restricción: no hay datos que migrar. Se prueba como las migraciones anteriores (`SchemaMigrationTest` y una prueba de migración propia que inserta una fila `REVOKED` y comprueba que antes de `V10` la restricción la rechaza).

### 3. Un servicio de revocación en `moderation.application`

`CompanyVerificationRevocationService.revoke(actor, verificationId, reason)` hace todo en una transacción (todo o nada):

```
verificación (bloqueo de escritura) ---- estado != VERIFIED ? --> 409 VERIFICATION_NOT_REVOCABLE
     |
     +- verification.revoke(actor, motivo, ahora)
     +- account.revokeRole(EMPLOYER, ahora)
     +- ofertas JOB ACTIVE de la cuenta --> offer.inactivate(motivo, ahora)   [una a una]
     +- auditoría: COMPANY_VERIFICATION_REVOKED (USER) + INACTIVATED (OFFER, una por oferta)
     +- aviso al autor: USER / COMPANY_VERIFICATION_REVOKED
```

Vive en `moderation` porque debe tocar verificación, cuenta, ofertas, auditoría y avisos, y esa es la dirección de dependencia que ya existe (`moderation` conoce `auth` y `offers`); ponerlo en `CompanyVerificationService` obligaría a `auth` a importar `moderation`. `CompanyVerificationService` se queda con el listado por estado.

**Concurrencia:** se lee la verificación con `findByIdForUpdate` (bloqueo de escritura, como `JobOfferRepository.findByIdForUpdate`); la segunda revocación espera, ve `REVOKED` y responde `409`. Así las ofertas se inactivan y el aviso se envía una sola vez.

### 4. `JobOffer.inactivate` y qué ofertas se tocan

`JobOffer.inactivate(reason, now)` pasa `ACTIVE` a `INACTIVE` y fija `reviewReason` (el campo que «Mis ofertas» ya muestra como «Motivo: …»); sobre otro estado no hace nada y devuelve `false`. La consulta es `JobOfferRepository.findAllByAuthor_IdAndTypeAndStatus(authorId, JOB, ACTIVE)`, sin parámetros opcionales. Las ofertas `SERVICE` y las que no están `ACTIVE` no se tocan; la lista es la de una sola empresa, así que no hace falta paginar.

### 5. Recuperación: editar y reaprobar

No se crea un flujo nuevo de restauración. Con la empresa de nuevo verificada, `OfferService.update` ya acepta una oferta `INACTIVE` y la pasa a `PENDING_REVIEW`; sin el rol, `requireEmployerForJob` la rechaza con `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`. Pasar por moderación es deliberado: la empresa vuelve a ser verificada, pero el contenido pudo ser parte del problema. El flujo automático con fecha y causa es del #32.

### 6. Listado por estado

`GET /admin/company-verifications?status=` con `status` opcional (por defecto `PENDING`); dos consultas derivadas (`findAllByStatus` ya existe) y el estado se valida en el controlador como enum, por lo que nunca llega nulo a PostgreSQL. Orden por defecto `submittedAt` con `id` de desempate y lista blanca `submittedAt` e `id` (las mismas de `/pending`, que no cambia).

### 7. Error nuevo

`VERIFICATION_NOT_REVOCABLE` (`409`, «Solo se puede revocar una verificación vigente.»), al lado de `VERIFICATION_REQUEST_NOT_PENDING`. El motivo en blanco es `VALIDATION_FAILED` por `@NotBlank @Size(max = 500)` del DTO, igual que el rechazo con motivo.

### 8. Interfaz

- `AdminApiService`: `companyVerifications(status)` y `revokeCompanyVerification(id, reason)`; el tipo `CompanyVerificationResponse.status` gana `REVOKED`.
- `admin-company-verifications-page`: un selector «Pendientes» / «Verificadas» (señal de filtro), la carga recibe el estado, la tarjeta de una verificada muestra «Revocar verificación» con el campo de motivo y un paso de confirmación inline (patrón del cierre de oferta en `my-offers`), con la regla de punto 13 (el error de campo bajo el campo y el general junto al botón) y `finalize()` en cada llamada.
- `company-verification-page`: el estado `REVOKED` se rotula «Verificación revocada» (variante `danger`), muestra el motivo y reutiliza el formulario de reenvío que ya existe para `REJECTED`.
- `core/moderation/notice-labels.ts`: el rótulo `USER` / `COMPANY_VERIFICATION_REVOKED`; su spec ya recorre las combinaciones que emite el backend y se actualiza con la nueva.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato: `ApiResponse<T>` en la firma | `revocation` devuelve `ApiResponse<CompanyVerificationResponse>` (mismo objeto que `review`) y el listado `ApiResponse<PageResponse<CompanyVerificationResponse>>`; `EnvelopeCoverageTest` los recorre |
| Acción sobre recurso existente → `200` con el mismo objeto que su consulta | La revocación responde la verificación, como `review` |
| Colección paginada en base de datos, orden por defecto y lista blanca | Listado con `PageRequests.resolve`, `submittedAt` + `id` y `PageResponse.of` |
| Sin parámetros opcionales hacia PostgreSQL | Consultas derivadas separadas por estado y por autora; el estado se resuelve a enum antes |
| Entradas inválidas → 400, nunca 500 | `status` desconocido y `id` no numérico → `INVALID_PARAMETER`; motivo en blanco → `VALIDATION_FAILED` |
| Errores con `code` del catálogo y documentados | `VERIFICATION_NOT_REVOCABLE` en `ErrorCode` y `docs/api.md`; `ErrorCatalogDocTest` |
| Roles leídos de la cuenta | `/admin/**` ya lo hace; la regla de publicar lee `author.isEmployer()` |
| Migraciones versionadas (`docs/database-migrations.md`) | `V10`, con su prueba |
| Un archivo de lógica de negocio, un archivo de prueba | `CompanyVerificationRevocationServiceTest`, `JobOfferTest`, `CompanyVerificationTest` y los repositorios con su prueba de integración |
| Frontend: `finalize()` (12), errores donde se mira (13), estados de carga (11), reutilizar (7) | Ver «Interfaz»; el patrón de confirmación es el de `my-offers` |
| Formato de HTML y CSS | Prettier por sección y `format:check` final |

No hay desviaciones del contrato ni patrones nuevos que documentar como estándar.

## Risks / Trade-offs

- **[Una empresa revocada sigue con `ROLE_EMPLOYER` en su token hasta 1 hora]** → Nada del servidor se autoriza por ese rol; las reglas leen el rol de la cuenta. `GET /me` ya lo refleja, y la cabecera y los guards de interfaz leen de ahí.
- **[Ofertas inactivas sin salida automática hasta el #32]** → La empresa puede recuperarlas editándolas tras reverificarse; si nunca lo hace, quedan privadas. El #32 cerrará las que pasen el plazo y deberá incluir esta causa.
- **[Ofertas `JOB` en `PENDING_REVIEW` de la empresa revocada]** → No se tocan y moderación podría aprobarlas. Se anota en `docs/TODO.md` (rechazar la aprobación de una oferta `JOB` de una cuenta sin el rol); no es parte de este change.
- **[Reutilizar `reviewReason` para el motivo de revocación]** → Se pierde el motivo de la aprobación anterior; queda en el historial solo la acción de revocación. Aceptable: la aprobación no se registra hoy en `moderation_actions`.
- **[Inactivar una a una]** → Una empresa tiene pocas ofertas activas; no justifica una actualización masiva. Si creciera, es una consulta aparte.
- **[Revocar a quien tiene postulaciones abiertas]** → Quedan visibles sin contacto, y el postulante ve su estado sin cambios. El efecto sobre ellas lo decide el #32.

## Migration Plan

`V10` se aplica sola al desplegar: solo amplía una restricción, sin datos. Backend y frontend se despliegan juntos (la pantalla usa los endpoints nuevos). Reversión: revertir el código y, si ya hay filas `REVOKED`, volver esas filas a `REJECTED` antes de restaurar la restricción antigua (documentado en la tarea de migración).

## Open Questions

- Ninguna que cambie specs o tareas. Si solo `ADMIN` debería poder revocar, es cambiar el `@PreAuthorize` del controlador y un escenario; por defecto la revocación va con el mismo permiso que aprobar y rechazar.
