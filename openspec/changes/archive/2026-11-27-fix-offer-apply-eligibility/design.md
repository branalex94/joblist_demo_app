## Context

Motivación y alcance en `proposal.md`. Estado actual verificado en el código:

- `JobApplicationService.apply` ya rechaza: cuenta no elegible, oferta inexistente (`OFFER_NOT_FOUND`), oferta no activa (`OFFER_NOT_AVAILABLE`), oferta propia (`CANNOT_APPLY_TO_OWN_OFFER`) y duplicado (`ALREADY_APPLIED`, por `existsByOffer_IdAndApplicant_Id` y por la restricción única `uk_job_application_offer_applicant`). Ninguna de esas reglas mira el estado de la postulación previa: una `ACCEPTED` también bloquea.
- El detalle público `GET /offers/{id}` solo responde para ofertas `ACTIVE`, así que una oferta cerrada no se abre; el botón solo puede mostrarse sobre una oferta activa.
- `offer-detail-page` muestra «Postularme» si `session.isAuthenticated()`; no mira `authorId`, el tipo de oferta ni las postulaciones propias. Tras postularse con éxito `applying` vuelve a `false` y el botón queda disponible.
- `PublicOffer` ya trae `authorId` y `type`. `ReporterAccountService` ya consulta `GET /me` una vez por sesión y expone `accountId()` y `state()`; `app-report-action` lo usa para esconder «Reportar» en lo propio. `applicationStatusLabel` (`features/home/home-labels.ts`) rotula los estados.
- `GET /applications/mine` pagina con orden por defecto `appliedAt` descendente y lista blanca `appliedAt`, `id`; no admite filtros.

## Goals / Non-Goals

**Goals:** que una cuenta de empresa no pueda postularse (en el servidor y en la pantalla) y que la pantalla refleje lo que el servidor ya hace cumplir: no ofrecer postularse a quien es la autora, a quien ya se postuló ni en ofertas de servicio, y mostrar en su lugar el estado que corresponde.

**Non-Goals:** rechazar en el servidor las postulaciones a `SERVICE` y bloquear `GET /applications/mine` a las empresas (ver «Fuera de alcance» del proposal): ocultar «Mis postulaciones» es solo comodidad de interfaz.

## Decisions

### 1. Filtro `offerId` en `GET /applications/mine`

Se agrega `@RequestParam(required = false) Long offerId`. Con `offerId` el servicio usa `findAllByApplicant_IdAndOffer_Id(applicantId, offerId, pageable)`; sin él, la consulta actual. **Son dos consultas derivadas distintas** y el parámetro nunca llega nulo a una función de PostgreSQL (regla de diseño sobre parámetros opcionales). Un `offerId` menor que 1 se rechaza en el controlador con `ApiException(INVALID_PARAMETER)` y un detalle `{ field: offerId, code: INVALID_VALUE }`, igual que `action` en `AdminModerationController`; uno no numérico lo rechaza el manejo existente de tipos de parámetro.

*Alternativas descartadas:*
- **Recorrer `GET /applications/mine` completo** (`getAllPages`, hasta 50 páginas de 100) en cada detalle: carga innecesaria y crece con el historial.
- **Un endpoint nuevo** (`/applications/mine/by-offer/{id}` con `404` si no hay): el «no hay» es el caso normal y un `404` obligaría al frontend a tratarlo como error. Un filtro devuelve la misma forma y una página vacía.
- **Embeber la postulación en `PublicOffer`**: el detalle es público y sin sesión; mezclar datos de la persona rompe el almacenamiento en caché y el contrato.

### 2. Una cuenta de empresa no se postula: regla en el servidor, leída de la cuenta

`JobApplicationService.apply` carga la cuenta con `findWithRolesById` (hoy usa `findById`, que no trae los roles) y, si tiene el rol `EMPLOYER`, lanza `ApiException(EMPLOYER_CANNOT_APPLY)`: `403`, «Una cuenta de empresa no puede postularse a ofertas.», en el catálogo de `ErrorCode` y de `docs/api.md`. El rol sale de la base y no del token: una empresa recién verificada, con un token anterior, queda bloqueada de inmediato, y una a la que se revoca la verificación recupera el derecho sin esperar a renovar.

**Orden de las reglas en `apply`:** cuenta elegible → oferta existente → oferta activa → oferta propia → **cuenta de empresa** → duplicado. La regla va después de las de la oferta por dos razones: una autora de una oferta `JOB` es siempre `EMPLOYER` y debe seguir recibiendo `CANNOT_APPLY_TO_OWN_OFFER`, que es el error más preciso (y el que ya esperan las pruebas y el E2E), y un error de la oferta no depende de quién pregunta, así que no se mezcla con el permiso.

*Alternativas descartadas:*
- **Solo en la interfaz**: no protege nada; cualquiera llama a la API.
- **Leer el rol del token** (`hasRole`): se desactualiza hasta renovar la sesión y los tokens de acceso duran minutos; el proyecto ya lee los roles de la cuenta en `/admin/**` por la misma razón.
- **`409`** como conflicto de estado: no lo es, es un permiso (`403` según el contrato).
- **Quitar el rol al postularse o impedir verificar la empresa a quien ya tiene postulaciones**: cambia producto y no se pide.

Una postulación hecha antes de verificar la empresa se conserva: la regla solo bloquea las nuevas.

### 3. La interfaz decide con un estado explícito, no con condiciones sueltas

El detalle calcula un único estado de la zona de acción a partir de tres insumos: la oferta, la cuenta (`ReporterAccountService`) y la postulación propia. Un tipo cerrado lo hace comprobable:

```
SERVICE (cualquier sesión)  -> 'service'        (sin acción de postular; queda «Ver contacto»)
sin sesión                  -> 'guest'          (enlace «Inicia sesión para postularte»)
cuenta cargando / consultando postulación -> 'loading'
accountId === authorId      -> 'owner'          («Esta es tu oferta»)
cuenta con rol EMPLOYER     -> 'employer'       («Con una cuenta de empresa no puedes postularte…» + «Buscar trabajadores»)
postulación existe          -> 'applied'        (estado + «Mis postulaciones»)
consulta de postulación falló -> 'unavailable'  (error + reintentar)
si no                       -> 'can-apply'      (botón)
```

El orden importa: `service` y `guest` no necesitan la cuenta; `owner` y `employer` se resuelven antes de consultar la postulación (la autora no tiene postulación a lo suyo y a una empresa no se le ofrece postularse, así que no se pide); `owner` va primero porque es el mensaje más útil para quien publica. Una empresa con una postulación anterior a su verificación ve el mensaje de empresa; su historial sigue en «Mis postulaciones». El rol sale de `GET /me` (`roles`), que `ReporterAccountService` ya consulta una vez por sesión y ahora también expone (`isEmployer`). Mientras no se sabe, el estado es `loading` y **nunca** `can-apply`: así el botón no puede pulsarse antes de saber si corresponde.

Una cuenta no verificada o suspendida sigue viendo el botón y recibe `ACCOUNT_NOT_ELIGIBLE_TO_APPLY` al pulsar, como hoy: esa regla no está en el alcance.

### 4. Tras postularse se pasa a `applied` con la respuesta del `POST`

`POST /applications` ya devuelve la postulación; el detalle la guarda como postulación propia y muestra «Ya te postulaste · Estado: Enviada», sin volver a consultar. Un `409 ALREADY_APPLIED` (por ejemplo, desde otra pestaña) pasa también a consultar la postulación para mostrar su estado real en lugar de dejar el botón y el error.

### 5. «Mis postulaciones» se oculta a las empresas con el mismo dato, no con el token

La cabecera, el dashboard y la ruta `/my-applications` deciden con el rol de `GET /me`, y no leyendo el token en el navegador: el token lleva el claim `roles` y se puede decodificar, pero se queda con los roles de cuando se emitió (hasta 1 hora) y mostraría u ocultaría cosas con un rol ya cambiado, mientras que `ReporterAccountService` ya consulta la cuenta una vez por sesión.

- **Cabecera y dashboard:** muestran «Mis postulaciones» y su sección solo cuando se sabe que la cuenta no es de empresa (`state()` distinto de `loading` y `isEmployer()` falso). Si `GET /me` falla (`unavailable`) se muestran, como a cualquier persona. Así la sección del dashboard no consulta `GET /applications/mine` para una empresa ni parpadea.
- **Ruta:** un guard `notEmployerGuard` para `my-applications`, que consulta la cuenta con `AccountApiService.getProfile()` y devuelve `UrlTree` a `DEFAULT_DESTINATION` si tiene `EMPLOYER`; si la consulta falla deja pasar. Se escribe como guard funcional junto a `auth.guards.ts` y se encadena después de `authGuard`.
- **Es solo interfaz:** `GET /applications/mine` no cambia y no se bloquea, porque devolver la lista propia no es un riesgo y no hay un código de error que justificar. El historial de una empresa no se borra: si pierde el rol, vuelve a verlo.

*Alternativas descartadas:* decodificar el token (rol desactualizado hasta renovar); ocultarlo solo en la cabecera y dejar la ruta abierta (la dirección seguiría funcionando); bloquear el endpoint (cambia el contrato sin necesidad).

### 6. Reutilización

- `ReporterAccountService` para el id y el rol de la cuenta (ya se consulta una vez por sesión; se le agrega `isEmployer`).
- `applicationStatusLabel` para el rótulo del estado.
- `ApplicationsApiService.mineForOffer(offerId)` nuevo, sobre `mineRecent`-style (`page=0&size=1&offerId=`).

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API: `ApiResponse<T>` en la firma | `mine` ya declara `ApiResponse<PageResponse<ApplicantApplicationResponse>>`; no cambia |
| Colecciones paginadas en base de datos, orden por defecto con `id` de desempate y lista blanca de sort | Sin cambios: `appliedAt` descendente, `appliedAt` e `id`; las dos consultas derivadas paginan en la base |
| Sin parámetros opcionales hacia PostgreSQL | Dos consultas derivadas separadas; el controlador decide cuál usar |
| Entradas inválidas → 400, nunca 500 | `offerId` no numérico o menor que 1 → `INVALID_PARAMETER` |
| Errores con `code` del catálogo | `EMPLOYER_CANNOT_APPLY` (`403`) en `ErrorCode` y en `docs/api.md`; `ErrorCatalogDocTest` lo verifica |
| `POST /applications` declara `ApiResponse<T>` y los errores que le aplican | Sin cambios de firma; se suma el `403` a su contrato y a sus pruebas, junto a `401`, `400` y los `409` existentes |
| Roles leídos de la cuenta y no del token | `findWithRolesById`, como ya hace `/admin/**` |
| Un archivo de lógica de negocio, un archivo de prueba | `JobApplicationServiceTest` y `JobApplicationRepositoryIntegrationTest` ya existen y se amplían; el estado de la acción tiene su propio archivo y spec |
| Frontend: `finalize()` en cada llamada (punto 12) | La consulta de la postulación y el envío apagan su indicador con `finalize()`; el detalle actual lo hace solo en `complete` y se corrige en el mismo change |
| Frontend: errores donde la persona mira (punto 13) | El error de envío y el de la consulta se muestran en la zona de la acción |
| Estados de carga con texto contextual (punto 11) | «Revisando tu postulación…» |
| Reutilizar (punto 7) | `ReporterAccountService`, `AccountApiService`, `applicationStatusLabel`, `DEFAULT_DESTINATION`, `app-card`, `app-button` |
| Los specs vigentes que modifican dos changes | Este change parte del texto que deja `add-moderation-notices-ui` en `home-dashboards`; se archiva después de él |
| Formato de HTML/CSS | Prettier en cada sección y `format:check` al final |

No hay desviaciones del contrato ni patrones nuevos que documentar como estándar.

## Risks / Trade-offs

- **[Una petición más por detalle abierto con sesión]** → Solo cuando la persona no es la autora ni es una oferta `SERVICE`, con `size=1` y sobre un índice (la restricción única por oferta y postulante).
- **[La cuenta tarda en cargar y la zona queda en «cargando»]** → Si `GET /me` falla, `ReporterAccountService` queda `unavailable`: se muestra el botón (el servidor sigue siendo la defensa) en lugar de bloquear.
- **[Una empresa que también buscaba trabajo con la misma cuenta deja de poder postularse]** → Es la regla pedida. Mientras la empresa esté verificada no puede; si pierde la verificación, recupera el derecho. Su historial sigue visible.
- **[Una empresa que se postuló antes de verificarse pierde de vista su historial]** → Solo en la interfaz y mientras tenga el rol; los datos siguen en el servidor y vuelven a verse si pierde el rol.
- **[Dos changes modifican «Dashboard de usuario» y «Navegación global»]** → Se archiva primero `add-moderation-notices-ui`; este parte de su texto. Si se archivara al revés, el delta de este change reemplazaría el requisito sin los cambios de avisos.
- **[Pruebas existentes que postulan con una cuenta de empresa]** → Fallarían con `403`; se ajustan para postular con una cuenta común y se agrega la prueba del rechazo.
- **[Dejar visible el botón a una cuenta no verificada]** → Es el comportamiento actual y el servidor responde con un error claro; cambiarlo es otra decisión.
- **[El spec decía «sin que la postulación previa haya sido retirada»]** → Se reescribe el escenario a lo que el servidor hace (un duplicado en cualquier estado). Permitir volver a postularse tras retirar sería un cambio de producto y de restricción única; queda anotado.

## Migration Plan

Sin migraciones ni configuración; backend y frontend se despliegan juntos. El filtro es opcional, así que un frontend viejo contra el backend nuevo sigue funcionando. Reversión: revertir ambos.

## Open Questions

- Ninguna que cambie specs o tareas. Queda para decisión de producto, fuera de este change, qué significa «retirar» una postulación.
