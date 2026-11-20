# Design

## Context

- `GET /offers/{offerId}` es público (`permitAll` en `WebSecurityConfig` para `/api/offers/*`) y devuelve `PublicOfferResponse`, que no lleva teléfono. `OfferResponse` (solo titular y administración) sí lo lleva. Una ruta de dos segmentos como `/api/offers/{id}/contact` no cae en ese `permitAll`: la cubre `/api/**` autenticado, igual que `/api/offers/mine` y `POST /api/offers/{id}/close`.
- `WhatsAppLinkBuilder` (`add-whatsapp-contact`, archivado) ya normaliza el teléfono y arma el enlace con el título de la oferta; `JobApplicationService.applicantContact` es el patrón de revelación (autoriza, lee el teléfono, devuelve `{ phone, whatsappUrl }`).
- Ya existen los códigos `VERIFIED_ACCOUNT_REQUIRED` (403, «cuenta activa y verificada»), `OFFER_NOT_FOUND` (404) y la familia 429 (`VERIFICATION_RESEND_*`). `UserAccount` expone `getStatus()` y `isPhoneVerified()`.
- La última migración es `V5`; la siguiente es `V6` (`docs/database-migrations.md`). Ver proposal.md para decisiones de producto.
- La oferta `SERVICE` no tiene rol ni empresa asociados: su autor es una persona cualquiera con los requisitos generales de publicación. Hoy `POST /applications` también acepta ofertas `SERVICE`; no se toca aquí.

## Goals / Non-Goals

**Goals:**
- Una sola vía para obtener el contacto de un servicio, autenticada, auditada y con tope de uso.
- Reutilizar `WhatsAppLinkBuilder` y el patrón de `applicantContact`, sin crear un canal paralelo.

**Non-Goals:**
- Un teléfono distinto del celular de la cuenta del autor, o un campo de contacto por oferta.
- Cambiar quién puede postularse a una oferta `SERVICE` o quitar el botón «Postularme» del detalle.
- Pantalla o consulta de administración sobre el registro de consultas (solo se persiste; leerlo es trabajo futuro, p. ej. `add-admin-metrics`).
- Limitar la consulta por IP o proteger contra raspado distribuido con muchas cuentas.

## Decisions

1. **Endpoint `GET /api/offers/{offerId}/contact` en `OfferController`, con la lógica en un `OfferContactService` aparte de `OfferService`.** Un servicio nuevo en `offers.application` concentra autorización, límite y registro, para no inflar `OfferService`. El controlador devuelve `ApiResponse<OfferContactResponse>` (`ApiResponse.ok`), sin `@ResponseStatus` (200, es una consulta; el registro es un efecto secundario y no crea un recurso direccionable). Alternativa: `POST /offers/{id}/contact-reveals` con 201; descartada porque el cliente no administra el registro y el patrón vigente (`GET /applications/{id}/contact`) es un GET.
2. **DTO `OfferContactResponse(String phone, String whatsappUrl)`.** Mismo contenido que `ApplicantContactResponse` pero otro recurso (el contacto del autor, no del postulante); un recurso, un DTO. Alternativa: reutilizar `ApplicantContactResponse`; descartada por acoplar dos recursos.
3. **Orden de comprobaciones**, para que cada fallo tenga un único resultado:
   1. sesión (401, lo da la capa de seguridad);
   2. cuenta que consulta activa y con teléfono verificado → si no, 403 `VERIFIED_ACCOUNT_REQUIRED` (reutiliza el código existente);
   3. oferta existente, `ACTIVE` y de autor con cuenta `ACTIVE` → si no, 404 `OFFER_NOT_FOUND` (no se distingue «no existe» de «no está visible», como `publicOffer`);
   4. tipo `SERVICE` → si es `JOB`, 409 `OFFER_CONTACT_NOT_AVAILABLE` (nuevo);
   5. no es el autor → si lo es, 409 `CANNOT_CONTACT_OWN_OFFER` (nuevo, análogo a `CANNOT_APPLY_TO_OWN_OFFER`);
   6. límite diario → 429 `CONTACT_REVEAL_LIMIT` (nuevo);
   7. se registra la consulta y se devuelve `{ phone, whatsappUrl }`.
   Que el autor sea suspendido o inactivo da 404 y no entrega el teléfono de una cuenta sancionada. El `404` también evita revelar si un id de oferta inactiva existe.
4. **Registro `offer_contact_reveals` (migración `V6`).** Columnas `id`, `offer_id` (FK a `job_offers`), `viewer_id` (FK a `user_accounts`), `revealed_at timestamptz`; índice `(viewer_id, revealed_at)` para el conteo del límite. Se inserta una fila por consulta entregada (también las repetidas de la misma oferta), de modo que el registro conserve cuántas veces se consultó. Entidad `OfferContactReveal` y repositorio propios, en `offers.domain` y `offers.persistence`. Alternativa: contador en memoria o en caché; descartada porque no sobrevive a reinicios (Render reinicia con frecuencia) ni sirve como auditoría.
5. **Límite diario: ventana móvil de 24 h sobre ofertas distintas.** Consulta `select count(distinct offer_id) from offer_contact_reveals where viewer_id = :v and revealed_at > :since` y, antes de rechazar, `existsByViewer_IdAndOffer_IdAndRevealedAtAfter`: una oferta ya revelada en la ventana se vuelve a entregar sin consumir cupo (recargar la página no debe castigar). Valor `app.contact.reveal-daily-limit=${APP_CONTACT_REVEAL_DAILY_LIMIT:30}` (decisión pendiente de `docs/TODO.md`; se adopta la recomendación de 30). Las dos consultas llevan parámetros siempre presentes (ids e instante), sin parámetros opcionales ni nulos sin tipo. Alternativas: día calendario (permite 60 en un cruce de medianoche y depende de la zona horaria) y contar filas en lugar de ofertas distintas (castiga recargas); descartadas.
6. **Concurrencia.** La comprobación del límite y la inserción no son atómicas; dos peticiones simultáneas de la misma cuenta pueden exceder el tope en una o dos ofertas. Se acepta: el tope es una barrera anti-raspado y no una cuota facturable, y bloquear la fila de la cuenta añadiría contención sin ganancia real. Se documenta en el servicio.
7. **Enlace y teléfono.** `OfferContactService` llama a `WhatsAppLinkBuilder.link(author.getPhone(), offer.getTitle())`. No se agrega ninguna propiedad de mensaje: reutiliza `app.contact.whatsapp-message` (su texto habla de «la oferta», válido para servicios).
8. **Seguridad.** Sin cambios en `WebSecurityConfig`: la ruta cae en `/api/**` autenticado. Se agrega una prueba que fija ese 401 para que un cambio futuro del `permitAll` no filtre el contacto.
9. **Frontend.** `OffersApiService.contact(offerId)` devuelve `OfferContact { phone; whatsappUrl }`. En `offer-detail-page`, para `type === 'SERVICE'`: si hay sesión, botón «Ver contacto» que llama al endpoint solo al activarlo (no al cargar, para que registro y límite reflejen revelaciones intencionales) y luego muestra el teléfono y el enlace «Contactar por WhatsApp» (`target="_blank"`, `rel="noopener noreferrer"`); sin sesión, el mensaje «Inicia sesión y verifica tu cuenta para ver el contacto» con enlace a `/login`. Los errores usan `failure.message` como el resto de la página (el `code` ya viene en el mensaje del backend). No se agrega un campo de verificación al estado de sesión: el backend es la fuente de verdad y su 403 se muestra tal cual. Para `JOB` no se muestra la acción.
10. **Códigos nuevos y documentación.** `OFFER_CONTACT_NOT_AVAILABLE` (409), `CANNOT_CONTACT_OWN_OFFER` (409) y `CONTACT_REVEAL_LIMIT` (429), con su fila en `docs/api.md` (`ErrorCatalogDocTest`). El endpoint nuevo se agrega a la tabla de ofertas de `docs/api.md` y a `scripts/e2e-api.ps1`.

## Cumplimiento

- **Contrato de la API:** el endpoint declara `ApiResponse<OfferContactResponse>`, los errores son `ApiException` con constante de `ErrorCode` y el sobre lo completa `ResponseBodyAdvice`. No devuelve colecciones, así que no hay orden por defecto ni lista blanca de sort. Errores que puede emitir: 401 `UNAUTHENTICATED`, 403 `VERIFIED_ACCOUNT_REQUIRED`, 404 `OFFER_NOT_FOUND`, 409 `OFFER_CONTACT_NOT_AVAILABLE` y `CANNOT_CONTACT_OWN_OFFER`, 429 `CONTACT_REVEAL_LIMIT`, 400 `INVALID_PARAMETER` (id no numérico). No hay cuerpo de entrada.
- **Un archivo de pruebas por archivo de lógica:** `OfferContactServiceTest` (nuevo) y se amplían `OffersContractTest` y la prueba de migraciones; el repositorio nuevo se cubre con una prueba de integración sobre PostgreSQL real (Testcontainers) porque su consulta cuenta ofertas distintas en una ventana.
- **Migración:** Flyway `V6`, según `docs/database-migrations.md`; `SchemaMigrationTest` verifica el esquema.
- **Frontend:** `docs/frontend_conventions.md` (pantalla standalone existente, sobre leído solo en `ApiHttpService` y el interceptor); modelos y servicio de `core/offers` con su spec.
- **Specs:** `job-offers` y `contact-channel` (deltas de este change); `job-applications` no cambia.
- Este change no define ni modifica ningún estándar transversal.

## Risks / Trade-offs

- [Raspado con muchas cuentas verificadas] → El límite por cuenta lo encarece pero no lo impide; el registro permite detectarlo después. Un control por IP o por dispositivo queda fuera.
- [Un autor puede perder el control de su número una vez revelado] → El contacto es el celular de su cuenta y la publicación de un servicio lo implica; la persona lo acepta al publicar (términos). Se advierte en el detalle de la oferta del propio autor solo si el producto lo pide más adelante.
- [Carrera en el límite diario] → Se acepta un exceso de una o dos ofertas (decisión 6).
- [El registro crece sin límite] → Una fila por consulta; con 30 consultas por cuenta y día el volumen del piloto es mínimo. La depuración queda para cuando exista una política de retención.
- [El detalle de un `SERVICE` ofrece «Postularme» y «Ver contacto» a la vez] → Es el comportamiento vigente de las postulaciones; unificarlo es otra decisión de producto.

## Migration Plan

1. Desplegar el backend con la migración `V6` (tabla nueva, sin datos que migrar).
2. Definir `APP_CONTACT_REVEAL_DAILY_LIMIT` en el entorno si se quiere un valor distinto de 30; las demás variables de contacto no cambian (documentarlo en `docs/deploy-render.md`).
3. Desplegar el frontend junto al backend.
4. Reversión: la tabla es aditiva y puede quedar sin uso; al retirar el frontend el endpoint queda inofensivo porque exige sesión verificada.
