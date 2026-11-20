# Design

## Context

- `OfferService.close` cierra una oferta `ACTIVE` del autor (`JobOffer.close`, `OFFER_STATE_INVALID` si no lo está) y `ModerationService.moderateOffer` aplica la acción `CLOSE` con `JobOffer.moderate` a cualquier oferta que no esté `CLOSED` ni `WITHDRAWN`. Son los dos únicos caminos que dejan una oferta en `CLOSED`; ninguno toca sus postulaciones.
- `ApplicationStatus` tiene `SUBMITTED`, `IN_REVIEW`, `ACCEPTED`, `REJECTED` y `WITHDRAWN`. `JobApplication.updateStatus` solo admite `SUBMITTED` a `IN_REVIEW`, `ACCEPTED` o `REJECTED` e `IN_REVIEW` a `ACCEPTED` o `REJECTED`; cualquier otra transición lanza `IllegalStateException`, que `JobApplicationService` traduce a `409` `APPLICATION_STATUS_INVALID`. `CLOSED` quedará fuera de esa tabla sin tocarla.
- `job_applications.status` tiene un `CHECK` generado por Hibernate (`job_applications_status_check`): agregar un valor al enum exige reemplazarlo (`docs/database-migrations.md`). Las últimas migraciones son `V1` a `V6`.
- `JobApplicationService` ya depende de `JobOfferRepository`. `GET /offers/{offerId}/applications` no mira el estado de la oferta, así que sigue funcionando sobre una oferta cerrada.
- «Tus ofertas» (`publish-offer-page`) muestra `offer.status` sin traducir, solo ofrece «Postulaciones» si la oferta está `ACTIVE` y siempre ofrece «Editar»; `localize-domain-labels` (#30) traducirá los estados de oferta propia.
- Ver proposal.md para las decisiones de producto.

## Goals / Non-Goals

**Goals:**
- Un único punto que cierre las postulaciones abiertas de una oferta, reutilizable por `add-offer-lifecycle-expiration`.
- Que el cierre de la oferta y el de sus postulaciones sean atómicos.
- Que el autor pueda cerrar desde «Tus ofertas» con confirmación en la página.

**Non-Goals:**
- Cerrar ofertas `INACTIVE`, el cierre automático y el cierre al suspender al autor (`add-offer-lifecycle-expiration`).
- Traducir todos los estados de oferta (#30): aquí solo se rotula `CLOSED`.
- Avisos fuera de la aplicación, reabrir ofertas o restaurar postulaciones.

## Decisions

1. **`ApplicationStatus.CLOSED` y `JobApplication.closeWithOffer()`.** El método pasa `SUBMITTED` e `IN_REVIEW` a `CLOSED` y no hace nada en los demás estados (`ACCEPTED`, `REJECTED`, `WITHDRAWN`, `CLOSED`), de modo que el cierre es idempotente. `updateStatus` no cambia: como `CLOSED` no es un destino admitido ni un origen con transiciones, fijarlo a mano o cambiar una postulación `CLOSED` ya da `409` `APPLICATION_STATUS_INVALID`. Alternativa: agregar una transición explícita a `updateStatus`; descartada porque expondría `CLOSED` como acción de la empresa.
2. **`ApplicationClosureService.closeOpenApplications(long offerId)` (paquete `applications.application`).** Carga con `findAllByOffer_IdAndStatusIn(offerId, [SUBMITTED, IN_REVIEW])` y llama a `closeWithOffer()` en cada una; JPA persiste el cambio con el `@Version` de la postulación. Es `@Transactional(propagation = MANDATORY)`: solo puede ejecutarse dentro de la transacción del cierre de la oferta, lo que hace el cierre atómico y evita que alguien lo invoque suelto. Alternativas: un `UPDATE` masivo en JPQL (esquiva `@Version` y la entidad) y un evento de dominio `OfferClosed` con un listener `BEFORE_COMMIT` (más maquinaria de la que hace falta con dos llamadores); descartadas. Si el volumen creciera, el `UPDATE` masivo es la salida.
3. **Dos llamadores, una sola regla.** `OfferService.close` y `ModerationService.moderateOffer` (solo cuando `action` es `CLOSE`) invocan el servicio después de que `JobOffer.close` o `moderate` terminan sin error. Si el cierre lanza `OFFER_STATE_INVALID` nunca se llega al servicio y nada cambia. No hay dependencia circular de beans: ambos servicios dependen de `ApplicationClosureService`, que solo depende de `JobApplicationRepository`.
4. **Migraciones separadas, según `docs/database-migrations.md`.**
   - `V7__add_closed_application_status.sql`: reemplaza `job_applications_status_check` incluyendo `CLOSED`.
   - `V8__close_applications_of_closed_offers.sql` (datos): pasa a `CLOSED` las postulaciones `SUBMITTED` e `IN_REVIEW` de ofertas que ya estén `CLOSED`, para que la invariante «una oferta cerrada no tiene postulaciones abiertas» valga también para lo cerrado antes de este change.
5. **Endpoints.** Ninguno cambia de firma ni de forma: `POST /offers/{id}/close` y `PATCH /admin/offers/{id}/moderation?action=CLOSE` devuelven la misma `ApiResponse<OfferResponse>`; `GET /applications/mine`, `GET /offers/{id}/applications` y `PATCH /applications/{id}/status` pueden mostrar o recibir el valor nuevo. No se agregan `ErrorCode`: se reutilizan `OFFER_STATE_INVALID`, `OFFER_NOT_FOUND`, `APPLICATION_STATUS_INVALID`, `UNAUTHENTICATED` e `INVALID_PARAMETER`. No hay colecciones nuevas, orden ni `sort`, ni consultas con parámetros opcionales: la consulta nueva lleva siempre el id y la lista de estados.
6. **Frontend: modelos y servicio.** `ApplicationStatus` gana `'CLOSED'` y `OffersApiService.close(id)` envía `POST /offers/{id}/close` y devuelve `OwnOffer`. Los `statusLabel` de `my-applications-page` y `employer-applications-page` rotulan `CLOSED` como «Oferta cerrada»; las acciones de la empresa ya solo aparecen para `SUBMITTED` e `IN_REVIEW`, así que desaparecen solas.
7. **Frontend: «Tus ofertas».** Para una oferta `ACTIVE`, «Cerrar oferta (vacante cubierta)» abre una confirmación en la misma tarjeta con el texto «Las postulaciones abiertas pasarán a "Oferta cerrada". Esta acción no se puede deshacer.» y los botones «Confirmar cierre» y «Cancelar». Mientras la solicitud está en curso el botón se deshabilita y se muestra `app-loading-state` («Cerrando la oferta…»); un error se muestra con `app-error-state` sin bloquear la página. Con la respuesta del servidor se reemplaza la oferta en la lista. Una oferta `CLOSED` se rotula «Vacante cerrada», no ofrece «Editar» (el backend responde `OFFER_NOT_EDITABLE`) ni «Cerrar», y conserva «Postulaciones» (visible para `ACTIVE` y `CLOSED`). El rótulo de los demás estados se queda como está hasta #30; el método que rotula `CLOSED` cae al valor sin traducir para el resto, de modo que #30 pueda extenderlo.
8. **Formato.** Los HTML y CSS tocados se formatean con Prettier (`npm run format` en `frontend`; el hook lo hace tras cada edición).

## Cumplimiento

- **Contrato de la API:** ningún endpoint nuevo ni forma nueva; todos siguen devolviendo `ApiResponse<T>` y los errores son `ApiException` con constantes de `ErrorCode` ya documentadas. `POST /offers/{id}/close` queda cubierto con sus cinco resultados por contrato (200, 401, 404, 409, 400).
- **Pruebas por archivo de lógica:** `ApplicationClosureServiceTest` (nuevo), `JobApplicationServiceTest`, `OfferServiceTest` y `ModerationServiceTest` (se amplían), una prueba de integración sobre PostgreSQL real del repositorio nuevo, `OffersContractTest` y `ApplicationsContractTest`, y una prueba de migración de `V8` al estilo de `TaxIdCheckDigitMigrationTest`.
- **Migraciones:** Flyway `V7` (estructura) y `V8` (datos) por separado; `SchemaMigrationTest` valida las entidades.
- **Frontend:** `docs/frontend_conventions.md` (estado de carga con texto contextual, acciones deshabilitadas y error sin bloquear), sobre leído solo en `ApiHttpService` y el interceptor, modelos y servicios de `core/*` con su spec.
- **Documentación:** `docs/api.md` (estado `CLOSED`, efecto del cierre y reglas de transición) y `scripts/e2e-api.ps1`.
- **Specs:** `job-offers` y `job-applications` (deltas de este change). No se define ni modifica ningún estándar transversal.

## Risks / Trade-offs

- [Una empresa cambia el estado de una postulación a la vez que se cierra la oferta] → El `@Version` de la postulación hace fallar a la transacción perdedora; el backend no traduce hoy el error de bloqueo optimista y respondería `500` `INTERNAL_ERROR`. La probabilidad es mínima en el piloto y no se corrige aquí; si aparece, se traduce a `409` en un change aparte.
- [El cierre carga todas las postulaciones abiertas de la oferta en memoria] → El volumen del piloto es pequeño; el `UPDATE` masivo queda como salida si crece.
- [El postulante solo ve el cambio al abrir «Mis postulaciones»] → Es el aviso acordado; las notificaciones fuera de la aplicación quedan fuera de alcance.
- [El rótulo «Vacante cerrada» convive con estados sin traducir en la misma lista] → Es transitorio hasta `localize-domain-labels` (#30), que extenderá el mismo método.

## Migration Plan

1. Desplegar el backend con `V7` (restricción) y `V8` (datos); ambas son rápidas y no requieren ventana.
2. Desplegar el frontend junto al backend: el frontend viejo mostraría `CLOSED` sin traducir.
3. Reversión: `V7` es aditiva y puede quedar sin uso; los datos de `V8` no se restauran, pero las postulaciones de ofertas cerradas no tenían ya ningún efecto.
