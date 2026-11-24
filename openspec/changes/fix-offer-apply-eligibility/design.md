## Context

Motivación y alcance en `proposal.md`. Estado actual verificado en el código:

- `JobApplicationService.apply` ya rechaza: cuenta no elegible, oferta inexistente (`OFFER_NOT_FOUND`), oferta no activa (`OFFER_NOT_AVAILABLE`), oferta propia (`CANNOT_APPLY_TO_OWN_OFFER`) y duplicado (`ALREADY_APPLIED`, por `existsByOffer_IdAndApplicant_Id` y por la restricción única `uk_job_application_offer_applicant`). Ninguna de esas reglas mira el estado de la postulación previa: una `ACCEPTED` también bloquea.
- El detalle público `GET /offers/{id}` solo responde para ofertas `ACTIVE`, así que una oferta cerrada no se abre; el botón solo puede mostrarse sobre una oferta activa.
- `offer-detail-page` muestra «Postularme» si `session.isAuthenticated()`; no mira `authorId`, el tipo de oferta ni las postulaciones propias. Tras postularse con éxito `applying` vuelve a `false` y el botón queda disponible.
- `PublicOffer` ya trae `authorId` y `type`. `ReporterAccountService` ya consulta `GET /me` una vez por sesión y expone `accountId()` y `state()`; `app-report-action` lo usa para esconder «Reportar» en lo propio. `applicationStatusLabel` (`features/home/home-labels.ts`) rotula los estados.
- `GET /applications/mine` pagina con orden por defecto `appliedAt` descendente y lista blanca `appliedAt`, `id`; no admite filtros.

## Goals / Non-Goals

**Goals:** que la pantalla refleje lo que el servidor ya hace cumplir: no ofrecer postularse a quien es la autora, a quien ya se postuló ni en ofertas de servicio, y mostrar en su lugar el estado que corresponde.

**Non-Goals:** cambiar las reglas del servidor (no se agregan rechazos ni códigos de error), el rol `EMPLOYER` y las postulaciones a `SERVICE` por la API (ver «Fuera de alcance» del proposal).

## Decisions

### 1. Filtro `offerId` en `GET /applications/mine`

Se agrega `@RequestParam(required = false) Long offerId`. Con `offerId` el servicio usa `findAllByApplicant_IdAndOffer_Id(applicantId, offerId, pageable)`; sin él, la consulta actual. **Son dos consultas derivadas distintas** y el parámetro nunca llega nulo a una función de PostgreSQL (regla de diseño sobre parámetros opcionales). Un `offerId` menor que 1 se rechaza en el controlador con `ApiException(INVALID_PARAMETER)` y un detalle `{ field: offerId, code: INVALID_VALUE }`, igual que `action` en `AdminModerationController`; uno no numérico lo rechaza el manejo existente de tipos de parámetro.

*Alternativas descartadas:*
- **Recorrer `GET /applications/mine` completo** (`getAllPages`, hasta 50 páginas de 100) en cada detalle: carga innecesaria y crece con el historial.
- **Un endpoint nuevo** (`/applications/mine/by-offer/{id}` con `404` si no hay): el «no hay» es el caso normal y un `404` obligaría al frontend a tratarlo como error. Un filtro devuelve la misma forma y una página vacía.
- **Embeber la postulación en `PublicOffer`**: el detalle es público y sin sesión; mezclar datos de la persona rompe el almacenamiento en caché y el contrato.

### 2. La interfaz decide con un estado explícito, no con condiciones sueltas

El detalle calcula un único estado de la zona de acción a partir de tres insumos: la oferta, la cuenta (`ReporterAccountService`) y la postulación propia. Un tipo cerrado lo hace comprobable:

```
SERVICE (cualquier sesión)  -> 'service'        (sin acción de postular; queda «Ver contacto»)
sin sesión                  -> 'guest'          (enlace «Inicia sesión para postularte»)
cuenta cargando / consultando postulación -> 'loading'
accountId === authorId      -> 'owner'          («Esta es tu oferta»)
postulación existe          -> 'applied'        (estado + «Mis postulaciones»)
consulta de postulación falló -> 'unavailable'  (error + reintentar)
si no                       -> 'can-apply'      (botón)
```

El orden importa: `service` y `guest` no necesitan la cuenta; `owner` se resuelve antes de consultar la postulación (la autora no tiene postulación a lo suyo, así que no se pide). Mientras no se sabe, el estado es `loading` y **nunca** `can-apply`: así el botón no puede pulsarse antes de saber si corresponde.

Una cuenta no verificada o suspendida sigue viendo el botón y recibe `ACCOUNT_NOT_ELIGIBLE_TO_APPLY` al pulsar, como hoy: esa regla no está en el alcance.

### 3. Tras postularse se pasa a `applied` con la respuesta del `POST`

`POST /applications` ya devuelve la postulación; el detalle la guarda como postulación propia y muestra «Ya te postulaste · Estado: Enviada», sin volver a consultar. Un `409 ALREADY_APPLIED` (por ejemplo, desde otra pestaña) pasa también a consultar la postulación para mostrar su estado real en lugar de dejar el botón y el error.

### 4. Reutilización

- `ReporterAccountService` para el id de la cuenta (ya se consulta una vez por sesión).
- `applicationStatusLabel` para el rótulo del estado.
- `ApplicationsApiService.mineForOffer(offerId)` nuevo, sobre `mineRecent`-style (`page=0&size=1&offerId=`).

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API: `ApiResponse<T>` en la firma | `mine` ya declara `ApiResponse<PageResponse<ApplicantApplicationResponse>>`; no cambia |
| Colecciones paginadas en base de datos, orden por defecto con `id` de desempate y lista blanca de sort | Sin cambios: `appliedAt` descendente, `appliedAt` e `id`; las dos consultas derivadas paginan en la base |
| Sin parámetros opcionales hacia PostgreSQL | Dos consultas derivadas separadas; el controlador decide cuál usar |
| Entradas inválidas → 400, nunca 500 | `offerId` no numérico o menor que 1 → `INVALID_PARAMETER` |
| Errores con `code` del catálogo | No se agregan códigos; `ErrorCatalogDocTest` sigue verde |
| Un archivo de lógica de negocio, un archivo de prueba | `JobApplicationServiceTest` y `JobApplicationRepositoryIntegrationTest` ya existen y se amplían; el estado de la acción tiene su propio archivo y spec |
| Frontend: `finalize()` en cada llamada (punto 12) | La consulta de la postulación y el envío apagan su indicador con `finalize()`; el detalle actual lo hace solo en `complete` y se corrige en el mismo change |
| Frontend: errores donde la persona mira (punto 13) | El error de envío y el de la consulta se muestran en la zona de la acción |
| Estados de carga con texto contextual (punto 11) | «Revisando tu postulación…» |
| Reutilizar (punto 7) | `ReporterAccountService`, `applicationStatusLabel`, `app-card`, `app-button` |
| Formato de HTML/CSS | Prettier en cada sección y `format:check` al final |

No hay desviaciones del contrato ni patrones nuevos que documentar como estándar.

## Risks / Trade-offs

- **[Una petición más por detalle abierto con sesión]** → Solo cuando la persona no es la autora ni es una oferta `SERVICE`, con `size=1` y sobre un índice (la restricción única por oferta y postulante).
- **[La cuenta tarda en cargar y la zona queda en «cargando»]** → Si `GET /me` falla, `ReporterAccountService` queda `unavailable`: se muestra el botón (el servidor sigue siendo la defensa) en lugar de bloquear.
- **[Dejar visible el botón a una cuenta no verificada]** → Es el comportamiento actual y el servidor responde con un error claro; cambiarlo es otra decisión.
- **[El spec decía «sin que la postulación previa haya sido retirada»]** → Se reescribe el escenario a lo que el servidor hace (un duplicado en cualquier estado). Permitir volver a postularse tras retirar sería un cambio de producto y de restricción única; queda anotado.

## Migration Plan

Sin migraciones ni configuración; backend y frontend se despliegan juntos. El filtro es opcional, así que un frontend viejo contra el backend nuevo sigue funcionando. Reversión: revertir ambos.

## Open Questions

- Ninguna que cambie specs o tareas. Quedan para decisión de producto, fuera de este change: impedir que una cuenta `EMPLOYER` se postule, y qué significa «retirar» una postulación.
