# Tasks

## 1. Backend: estado CLOSED de postulación y migraciones

- [x] 1.1 Crear `V7__add_closed_application_status.sql` que reemplaza `job_applications_status_check` incluyendo `CLOSED`, siguiendo `docs/database-migrations.md`; verificar con `SchemaMigrationTest`, ampliada para insertar una postulación `CLOSED` y comprobar que la restricción la acepta y sigue rechazando un valor desconocido.
- [x] 1.2 Agregar `ApplicationStatus.CLOSED` y `JobApplication.closeWithOffer()` (pasa `SUBMITTED` e `IN_REVIEW` a `CLOSED`; en cualquier otro estado no hace nada) sin cambiar `updateStatus`; verificar con `JobApplicationTest` (nuevo): cada estado de origen, idempotencia, y que `updateStatus` rechaza `CLOSED` como destino y como origen.
- [x] 1.3 Crear `V8__close_applications_of_closed_offers.sql` (datos) que pasa a `CLOSED` las postulaciones `SUBMITTED` e `IN_REVIEW` de ofertas ya `CLOSED`; verificar con `ClosedOfferApplicationsMigrationTest` (nuevo, al estilo de `TaxIdCheckDigitMigrationTest`): detiene Flyway en `V7`, inserta postulaciones abiertas y con resultado de ofertas cerradas, activas y de otra oferta, migra y comprueba que solo cambian las abiertas de ofertas cerradas.

## 2. Backend: cierre en cascada y contrato

- [x] 2.1 Agregar `JobApplicationRepository.findAllByOffer_IdAndStatusIn` y crear `ApplicationClosureService.closeOpenApplications(offerId)` (`@Transactional(propagation = MANDATORY)`); verificar con `ApplicationClosureServiceTest` (nuevo, repositorio simulado: cierra `SUBMITTED` e `IN_REVIEW`, deja las demás, sin postulaciones) y con `JobApplicationRepositoryIntegrationTest` (nuevo, PostgreSQL real con Testcontainers: filtro por estado, otra oferta y lista de estados siempre presente).
- [x] 2.2 Invocar el servicio desde `OfferService.close` y desde `ModerationService.moderateOffer` solo para la acción `CLOSE`, después de que el cierre de la oferta termina sin error; verificar con `OfferServiceTest` y `ModerationServiceTest` ampliadas (se invoca al cerrar con éxito; no se invoca si el cierre lanza `OFFER_STATE_INVALID`; no se invoca con `HIDE`, `REJECT`, `APPROVE` ni `RESTORE`).
- [x] 2.3 Ampliar `OffersContractTest` para `POST /offers/{id}/close` (200 con los seis campos del sobre y sin `status`, `statusCode` ni `error`; 401 `UNAUTHENTICATED`; 404 `OFFER_NOT_FOUND` ajena e inexistente; 409 `OFFER_STATE_INVALID` sin cambiar las postulaciones; 400 `INVALID_PARAMETER`), `ApplicationsContractTest` (el cierre del autor deja `CLOSED` las `SUBMITTED` e `IN_REVIEW` y respeta las `ACCEPTED` y `REJECTED`; `GET /applications/mine` y `GET /offers/{id}/applications` devuelven `CLOSED`; `PATCH` hacia `CLOSED` y sobre una `CLOSED` dan 409 `APPLICATION_STATUS_INVALID`; el contacto de una `CLOSED` da 200) y `ModerationContractTest` (la acción `CLOSE` por moderación cierra también las postulaciones); verificar con esas tres pruebas y `EnvelopeCoverageTest`.
- [x] 2.4 Documentar en `docs/api.md` el estado `CLOSED`, su efecto al cerrar (autor o moderación) y las reglas de transición, y alinear `scripts/e2e-api.ps1` (postulación abierta y otra aceptada, cierre de la oferta, comprobar `CLOSED` y `ACCEPTED` en «mis postulaciones» y el 409 al intentar cerrarla a mano); verificar ejecutando el script contra el backend reconstruido.

## 3. Frontend

- [x] 3.1 Agregar `'CLOSED'` a `ApplicationStatus`, rotularlo «Oferta cerrada» en `my-applications-page` (sin el enlace «Ver oferta», porque una oferta cerrada ya no es pública) y `employer-applications-page`, y agregar `OffersApiService.close(id)` (`POST /offers/{id}/close`, devuelve `OwnOffer`); verificar con `offers-api.service.spec.ts`, `employer-applications-page.component.spec.ts` (muestra «Oferta cerrada» y ninguna acción de estado) y un spec nuevo de `my-applications-page`, y con `npm run format:check` en los HTML y CSS tocados.
- [x] 3.2 En `publish-offer-page`, ofrecer «Cerrar oferta (vacante cubierta)» en las ofertas `ACTIVE` con confirmación en la tarjeta («Confirmar cierre» y «Cancelar»), estado de carga «Cerrando la oferta…» con la acción deshabilitada, error del servidor sin bloquear la página, y con la respuesta rotular la oferta «Vacante cerrada» sin «Editar» ni «Cerrar» y con «Postulaciones» para `ACTIVE` y `CLOSED`; formatear con Prettier; verificar con `publish-offer-page.component.spec.ts` (confirmar envía la solicitud y actualiza la tarjeta; cancelar no envía nada; carga y error; una oferta que no es `ACTIVE` no ofrece cerrar; una `CLOSED` conserva «Postulaciones») y `ng build`.

## 4. Documentación y verificación final

- [x] 4.1 Actualizar `docs/orden-de-implementacion.md` (marcar el #8 como implementado, anotar `V7` y `V8` como migraciones usadas y que la siguiente es `V9`, y dejar el #9 como siguiente de la Ola 2) y `docs/TODO.md` si quedara alguna duda de este change; verificar releyendo ambos archivos.
- [ ] 4.2 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida), `ng test`, `ng build` y `npm run format:check` sin pruebas omitidas ni archivos sin formatear, `scripts/e2e-api.ps1` contra el backend reconstruido, y comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`; recorrer en el navegador cerrar una oferta como autor (confirmar y cancelar), ver «Oferta cerrada» como postulante y como empresa.

## Workflow follow-up

- Archivar el change con `/opsx:archive` cuando se aprueben las pruebas; sincroniza los deltas de `job-offers` y `job-applications`.
