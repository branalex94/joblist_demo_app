# Design

## Context

Ver `proposal.md` (Por qué) y `specs/api-contract/spec.md` (requisitos). Estado actual relevante:

- **Errores:** `common/error` ya concentra la construcción en `ApiErrorFactory` (lo usan `GlobalExceptionHandler`, `ApiErrorController` y `SecurityErrorWriter`), con `ApiErrorResponse { timestamp, status, error, code, message, path, details }` y `ApiErrorDetail { field, code, message }`. El catálogo es el enum `ErrorCode`, y `ApiException` lleva el código y los detalles.
- **Éxitos:** los 19 controladores devuelven DTO directos, `Page<T>` de Spring, `List<T>`, `void` o `MessageResponse`; solo `register` usa `ResponseEntity`.
- **Paginación:** `PaginationParameterInterceptor` rechaza `page` y `size` inválidos en todo handler con `Pageable`; `SortWhitelist` rechaza propiedades de orden desconocidas; `spring.data.web.pageable.max-page-size=100`. Solo `/offers` y `/profiles` paginan. Los otros ~12 listados llaman a `findAll...OrderBy...` y devuelven la lista completa, y `ReportService.reviewQueue` agrega en memoria sobre todos los reportes abiertos.
- **Frontend:** todo el tráfico pasa por `ApiHttpService` (`get/post/put/patch/delete`), y `api-error.interceptor` convierte los errores en `ApiFailure`. Los servicios (`core/*/*-api.service.ts`) devuelven `Observable<T>` con `T` igual al DTO; `PagedResult<T>` es plano.
- **Salud:** `/api/public/health` solo se verifica por su 200 (health check de Render y `scripts/e2e-api.ps1`), así que cambiar su cuerpo es seguro.
- **Pruebas:** hay pruebas de contrato de error (`ErrorContractTest`, `ErrorEndpointsContractTest` sobre `PostgresIntegrationTest`, `PaginationContractTest` con `@WebMvcTest`).

## Goals / Non-Goals

**Goals:**
- Una sola forma de respuesta, tipada y verificable, para todos los endpoints actuales y futuros.
- Que el estándar no dependa de la disciplina de cada autor: el compilador y una prueba lo hacen cumplir.
- Que el frontend tenga un único punto de lectura de éxito y un único punto de lectura de error.

**Non-Goals:**
- Paginación por cursor, filtros nuevos o interfaces de paginación nuevas en las pantallas (cada una llega con su change).
- Versionado de la API o convivencia de dos formas: backend y frontend se despliegan juntos.
- Cambiar el catálogo de códigos de error o los estados HTTP de los errores (solo la forma que los transporta).
- Internacionalización de `msg`.

## Decisions

### 1. `ApiResponse<T>` explícito en cada firma, con un completador de contexto

Cada método de controlador declara `ApiResponse<T>` como tipo de retorno y lo construye con fábricas (`ApiResponse.ok(data)`, `ApiResponse.ok(data, msg)`, `ApiResponse.empty()` para `data: null`). El `timestamp` y el `path` los completa un `ResponseBodyAdvice` que solo actúa sobre cuerpos `ApiResponse` con `timestamp` nulo, usando el `Clock` de la aplicación y la ruta de la petición. Así los controladores no reciben `HttpServletRequest` ni `Clock`, y las respuestas de error (que `ApiErrorFactory` construye completas) pasan sin tocarse.

El record se serializa con `@JsonInclude(ALWAYS)` para que `data: null` aparezca siempre.

*Alternativas descartadas:*
- **Envolver automáticamente todo con un `ResponseBodyAdvice`:** los métodos seguirían devolviendo DTO, de modo que el contrato no se vería en la firma, OpenAPI no lo tiparía, y un controlador podría devolver `ResponseEntity<Object>` sin que nada falle.
- **Inyectar un `ResponseFactory` en cada controlador:** funciona, pero obliga a pasar la petición por cada método y repite construcción; el completador resuelve lo mismo en un solo lugar.

### 2. Estado HTTP solo en la cabecera

El record no tiene `status`, `statusCode` ni `error`. Los 201 se declaran con `@ResponseStatus(HttpStatus.CREATED)` sobre un método que sigue devolviendo `ApiResponse<T>`; `register` deja de usar `ResponseEntity`. Los errores toman el estado de `ErrorCode.status()` en el manejador, como hoy.

### 3. Migración del error dentro del mismo sobre

`ApiErrorFactory` pasa a devolver `ApiResponse<Void>` con `data` nulo, `code` igual al nombre de la constante de `ErrorCode`, `msg` igual al mensaje, `details` y contexto completos. `ApiErrorResponse` se elimina y `ApiErrorDetail` renombra `message` a `msg`. `GlobalExceptionHandler`, `ApiErrorController` y `SecurityErrorWriter` cambian solo el tipo que reciben de la fábrica. `ApiException`, `ErrorCode` y el catálogo documentado no cambian.

### 4. Colecciones: un tipo de página propio y un solo punto de entrada

`PageResponse<T>` (`content` y `page { size, number, totalElements, totalPages }`) se construye con `PageResponse.of(Page<T>)` y es el único `T` que puede ir dentro de `data` para una colección. Los servicios devuelven `Page<DTO>` y los controladores aceptan `Pageable`, lo que hace que `PaginationParameterInterceptor` ya los cubra sin cambios.

Para un orden estable y seguro, un asistente en `common/web` (`PageRequests`) valida el `Pageable` con `SortWhitelist`, y si no trae `sort` aplica el orden por defecto del listado más `id` como desempate. Cada listado declara su orden por defecto (el que ya tiene hoy: ascendente por fecha en las colas, descendente en historial y ofertas) y su lista blanca; los que hoy no aceptan `sort` aceptan solo `createdAt` e `id`, para que un orden desconocido sea 400 y no un 500.

Las consultas se paginan en la base de datos con `Pageable` en el repositorio. `reviewQueue` hoy agrega en memoria; pasa a una consulta agrupada (`group by` de tipo y id de objetivo, con su `count` para el total), no a un `PageImpl` sobre la lista completa.

*Alternativas descartadas:*
- **`PagedModel` de Spring Data (`@EnableSpringDataWebSupport(VIA_DTO)`):** quita los campos internos, pero su forma (`page.number`, sin `content` envuelto igual) la define Spring y puede cambiar; con un record propio el contrato es nuestro.
- **Dejar las colecciones pequeñas (categorías) como arreglo:** rompe la regla de una sola forma; se resuelve con `size` hasta 100 y el cliente pidiendo la página completa.

### 5. Acciones de estado: un DTO por recurso

Cada acción que cambia un recurso devuelve el DTO que devuelve su `GET`/listado (oferta, cuenta administrada, reporte, categoría). Los servicios de los 6 métodos `void` pasan a devolver la entidad mapeada. Las acciones sin recurso (`logout`, `verify-phone`, `resend-verification`, `recovery`, `recovery/confirm`) devuelven `ApiResponse.empty()`; `MessageResponse` se elimina. `login` y `refresh` devuelven `TokenPair` con 200. `RegisterAccountResponse` queda como `{ status }`.

### 6. Tipos coherentes

`targetId` pasa a `long` en `ModerationActionResponse`, `ModerationAppealResponse` y `ModerationNoticeResponse`. `status` de apelación y `targetType` y `action` pasan a enums donde el conjunto es cerrado; `actorId` sigue como texto. Como el almacenamiento hoy guarda estos valores como texto, la conversión es solo de serialización; si algún valor histórico no coincide con el enum, se normaliza en el mapeo y no con una migración (se verifica con una consulta antes de implementar). `AccountResponse` incorpora `id` y `roles`.

### 7. Cumplimiento verificado, no solo declarado

Dos pruebas: una de **forma** (`@WebMvcTest` con servicios simulados, por cada tipo de respuesta: recurso, colección, creación, acción de estado, acción sin resultado, error, 401/403) que verifica estado de cabecera y los seis campos exactos, y una de **cobertura** que recorre los handlers de la aplicación completa (`RequestMappingHandlerMapping`) y falla si alguno no devuelve `ApiResponse<…>` ni `ResponseEntity<ApiResponse<…>>`. Un endpoint nuevo con otra forma rompe el build, que es lo que convierte la regla en un estándar real.

### 8. Frontend: un helper de lectura y otro de error

`ApiHttpService` desenvuelve `data` de cada respuesta (`map(body => body.data)`), así que los servicios siguen devolviendo `Observable<T>` y las pantallas casi no cambian. Para las colecciones, el modelo `Page<T>` reemplaza a `PagedResult<T>` (con `page` anidado). Las pantallas que hoy muestran una lista completa (ofertas propias, postulaciones, colas de administración) usan un helper `getAllPages` que recorre las páginas con `size=100` hasta `totalPages`, para no truncar en silencio; las interfaces con paginación real llegan con sus changes. `api-error.interceptor` lee `code`, `msg`, `details[].msg` y `path` del sobre. Los textos de éxito que hoy venían del servidor (`message`) los pone la interfaz.

## Risks / Trade-offs

- **[Cambio de forma en todos los endpoints a la vez]** → Backend y frontend se despliegan juntos y es la única razón para el cambio masivo; el script `scripts/e2e-api.ps1` y las pruebas de contrato por módulo cubren cada ruta. Entre commits del change habrá momentos con backend y frontend desalineados, igual que en U1; la integración se valida en el grupo final.
- **[Verbosidad de `ApiResponse<…>` en cada firma]** → Las fábricas estáticas lo reducen a una línea, y a cambio el estándar queda a la vista y verificable.
- **[`reviewQueue` y otras agregaciones en memoria]** → Se reemplazan por consultas paginadas con conteo; si alguna no puede expresarse en JPQL se usa una consulta nativa con su `countQuery`, y nunca se pagina en memoria sobre `findAll`.
- **[`getAllPages` puede ser costoso con colecciones muy grandes]** → Se acota a un máximo de páginas y está pensado como puente hasta que cada pantalla tenga su propia paginación; la paginación por cursor es trabajo posterior.
- **[`msg` de éxito escrito en el servidor]** → Es descriptivo y fijo por tipo de respuesta; la interfaz no depende de él, de modo que internacionalizar o cambiarlo no afecta al comportamiento.
- **[Un `code` de éxito constante (`OK`) carga poca información]** → Es intencional: el discriminante real es el estado HTTP, y el `code` solo importa en errores.
- **[Valores históricos que no encajan en un enum]** → Se revisan con una consulta de lectura antes de implementar y se normalizan en el mapeo.

## Migration Plan

1. No hay migración de base de datos ni variables nuevas.
2. Implementar y verificar el backend por módulo, luego el frontend, y finalmente actualizar `scripts/e2e-api.ps1`, `docs/api.md` y el bloque de contrato de `openspec/config.yaml`.
3. Desplegar backend y frontend en la misma versión; el health check de Render (`/api/public/health`) sigue funcionando porque solo espera 200.
4. Reversión: revertir ambos despliegues juntos; no hay datos que deshacer.
5. Al archivar el change, el spec `api-contract` queda con el contrato completo y se retira de `config.yaml` el texto "hasta que estén archivados".
