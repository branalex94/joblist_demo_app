# Tasks

## 1. Backend: registro de consultas y límite

- [x] 1.1 Crear la migración `V6__add_offer_contact_reveals.sql` (`offer_contact_reveals`: `id`, `offer_id` y `viewer_id` con FK, `revealed_at timestamptz`, índice `(viewer_id, revealed_at)`) siguiendo `docs/database-migrations.md`; verificar con `SchemaMigrationTest` (tabla, FK e índice presentes) y el arranque sobre Testcontainers.
- [x] 1.2 Crear la entidad `OfferContactReveal` y `OfferContactRevealRepository` con dos consultas de parámetros siempre presentes: ofertas distintas reveladas por una cuenta desde un instante y existencia de una revelación de esa cuenta y oferta desde un instante; verificar con una prueba de integración sobre PostgreSQL real (`OfferContactRevealRepositoryIntegrationTest`) que cubre sin filas, una oferta repetida (cuenta una), ofertas distintas, filas fuera de la ventana y filas de otra cuenta.
- [x] 1.3 Agregar `app.contact.reveal-daily-limit` (`APP_CONTACT_REVEAL_DAILY_LIMIT`, `30`) en `application.properties` y documentarla en `docs/deploy-render.md`; verificar que `OfferContactServiceTest` (tarea 2.2) la lee con un valor distinto del predeterminado.

## 2. Backend: endpoint de contacto del servicio

- [x] 2.1 Agregar `ErrorCode.OFFER_CONTACT_NOT_AVAILABLE` (409), `CANNOT_CONTACT_OWN_OFFER` (409) y `CONTACT_REVEAL_LIMIT` (429) con su fila en el catálogo de `docs/api.md`; verificar con `ErrorCatalogDocTest`.
- [x] 2.2 Crear `OfferContactResponse` y `OfferContactService` con las comprobaciones en el orden del diseño (cuenta activa y verificada, oferta activa de autor activo, tipo `SERVICE`, no ser el autor, límite, registro y enlace con `WhatsAppLinkBuilder`) y `OfferContactServiceTest`: cuenta sin verificar o suspendida, oferta inexistente, no activa o de autor no activo, oferta `JOB`, autor consultando su oferta (sin registro), límite alcanzado con oferta nueva (429), oferta ya revelada con el límite alcanzado (200), entrega normal con registro y teléfono con y sin indicativo; verificar con esa prueba.
- [x] 2.3 Agregar `GET /api/offers/{offerId}/contact` a `OfferController` devolviendo `ApiResponse<OfferContactResponse>` sin tocar `WebSecurityConfig`; verificar con `OffersContractTest`.
- [x] 2.4 Ampliar `OffersContractTest` para el endpoint: 200 con `{ phone, whatsappUrl }` y los seis campos del sobre (y sin `status`, `statusCode` ni `error`), 401 `UNAUTHENTICATED` sin sesión, 403 `VERIFIED_ACCOUNT_REQUIRED`, 404 `OFFER_NOT_FOUND` (inexistente, en revisión y de autor suspendido), 409 `OFFER_CONTACT_NOT_AVAILABLE`, 409 `CANNOT_CONTACT_OWN_OFFER`, 429 `CONTACT_REVEAL_LIMIT` (con el límite bajado en la prueba) y 400 `INVALID_PARAMETER`; además, que `GET /offers` y `GET /offers/{id}` de un servicio activo no incluyen teléfono ni enlace; verificar con `OffersContractTest` y `EnvelopeCoverageTest`.
- [x] 2.5 Documentar el endpoint en `docs/api.md` (respuesta, errores y que el contacto no va en las respuestas públicas) y alinear `scripts/e2e-api.ps1`: un servicio activo se consulta con una cuenta verificada (`whatsappUrl` empieza por `https://wa.me/` y contiene el teléfono del autor), el visitante recibe 401 y un empleo recibe 409; verificar ejecutando el script contra el backend reconstruido.

## 3. Frontend

- [x] 3.1 Agregar `OfferContact` y `OffersApiService.contact(offerId)` en `core/offers` con su spec; verificar con `offers-api.service.spec.ts`.
- [x] 3.2 En `offer-detail-page`, mostrar para `SERVICE` la acción «Ver contacto» (con sesión) que consulta solo al activarla y luego el teléfono y «Contactar por WhatsApp» (`target="_blank"`, `rel="noopener noreferrer"`), el mensaje «Inicia sesión y verifica tu cuenta para ver el contacto» con enlace a `/login` (sin sesión) y el mensaje del error ante `VERIFIED_ACCOUNT_REQUIRED`, `CANNOT_CONTACT_OWN_OFFER` o `CONTACT_REVEAL_LIMIT`; no mostrar la acción en ofertas `JOB`; verificar con `offer-detail-page.component.spec.ts` (sin sesión no llama al servicio, una oferta `JOB` no ofrece contacto, el éxito muestra teléfono y enlace, el error muestra el mensaje).

## 4. Documentación de decisiones y verificación final

- [x] 4.1 Marcar como decidido en `docs/TODO.md` el límite diario de `add-service-offer-contact` (30 contactos distintos por cuenta y 24 h, configurable); en `docs/orden-de-implementacion.md` marcar #7 como hecho y corregir la tabla de estado de la Ola 2 (están archivados #4b, #5 y #6); verificar releyendo ambos archivos.
- [ ] 4.2 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida), `ng test` y `ng build` sin pruebas omitidas y `scripts/e2e-api.ps1` contra el backend reconstruido; comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`; recorrer en el navegador el detalle de un servicio como visitante, como cuenta verificada y como autor.

## Workflow follow-up

- Archivar el change con `/opsx:archive` cuando se aprueben las pruebas; sincroniza los deltas de `job-offers` y `contact-channel`.
