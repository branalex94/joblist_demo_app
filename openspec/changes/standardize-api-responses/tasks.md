# Tasks

## 1. Sobre de respuesta y paginación base

- [x] 1.1 Crear en `common.web` el record `ApiResponse<T>` (`data`, `code`, `msg`, `details`, `timestamp`, `path`) con `@JsonInclude(ALWAYS)`, la constante `OK` y las fábricas `ok(data)`, `ok(data, msg)` y `empty()`; verificar con `ApiResponseTest` que la serialización tiene exactamente los seis campos, que `data` nulo sale como `null`, que `details` nunca es nulo y que no existen `status`, `statusCode` ni `error`
- [x] 1.2 Crear el `ResponseBodyAdvice` que completa `timestamp` (ISO-8601 UTC, con el `Clock` del proyecto) y `path` en los cuerpos `ApiResponse` que los traen nulos, sin tocar los ya completos; verificar con una prueba `@WebMvcTest` que un controlador que devuelve `ApiResponse.ok(...)` sale con ambos campos y que un error ya completo no se modifica
- [x] 1.3 Crear `PageResponse<T>` con `content` y `page { size, number, totalElements, totalPages }` y su constructor `PageResponse.of(Page<T>)`; verificar con una prueba unitaria que la serialización contiene solo esos campos y ninguno de `pageable`, `sort`, `empty`, `first`, `last`
- [x] 1.4 Crear el asistente `PageRequests` en `common.web` que valida el `Pageable` con `SortWhitelist` y, si no trae `sort`, aplica el orden por defecto del listado más `id` como desempate; verificar con pruebas que un `sort` desconocido responde 400 `INVALID_PARAMETER`, que sin `sort` el orden es determinista y que dos páginas consecutivas no repiten elementos
- [x] 1.5 Documentar en `docs/api.md` la sección "Respuestas" (sobre, campos, `code` de éxito, estado solo en la cabecera, paginación total) y verificar que cada campo descrito aparece en `ApiResponseTest`

## 2. Migración del error al sobre

- [x] 2.1 Renombrar `message` a `msg` en `ApiErrorDetail`, hacer que `ApiErrorFactory` devuelva `ApiResponse<Void>` (`data` nulo, `code` igual al nombre de `ErrorCode`, `msg`, `details`, `timestamp`, `path`) y eliminar `ApiErrorResponse`; verificar con `ApiErrorFactoryTest` actualizado que no hay `status` ni `error`, que `details` nunca es nulo y que `timestamp` sale en ISO-8601 UTC
- [x] 2.2 Adaptar `GlobalExceptionHandler`, `ApiErrorController` y `SecurityErrorWriter` al nuevo tipo de la fábrica sin cambiar estados ni códigos; verificar con `ApiErrorControllerTest` y `WebSecurityConfigTest` actualizados que 401, 403, 404 de ruta, 405 y 415 traen el sobre con el estado correcto en la cabecera
- [x] 2.3 Actualizar `ApiErrorAssertions`, `ErrorContractTest` y `ErrorEndpointsContractTest` al sobre (`msg`, `details[].msg`, ausencia de `status` y `error`); verificar que toda la suite de contrato de errores pasa con `./mvnw test`
- [x] 2.4 Documentar el sobre de error y la tabla de códigos como referencia para el frontend en la sección "Errores" de `docs/api.md`; verificar con `ErrorCatalogDocTest` que cada `ErrorCode` sigue apareciendo con su estado

## 3. Autenticación y sesión (backend)

- [x] 3.1 Hacer que `AuthController` devuelva `ApiResponse`: `register` con 201 y `data { status }` (sin `message`), `login` y `refresh` con 200 y `TokenPair`, y `verify-phone`, `resend-verification`, `logout`, `recovery` y `recovery/confirm` con 200 y `ApiResponse.empty()`; eliminar `MessageResponse` y ajustar `RegisterAccountResponse`; verificar con una prueba de contrato por endpoint (estado, los seis campos, y el `code` de cada error posible)
- [x] 3.2 Añadir `id` y `roles` a `AccountResponse` y hacer que `AccountController` (`GET` y `PATCH /api/me`) devuelva `ApiResponse<AccountResponse>`; verificar con pruebas de contrato que `data.id` es numérico, `data.roles` es una lista de textos y que sin token responde 401 `UNAUTHENTICATED`
- [x] 3.3 Documentar en `docs/api.md` las respuestas de `/api/auth/**` y `/api/me`; verificar que cada endpoint de esas rutas figura con su estado de éxito y su `data`

## 4. Verificación de empresa y administración de cuentas (backend)

- [x] 4.1 Hacer que `CompanyVerificationController` devuelva `ApiResponse` y que `POST /api/me/company-verification` responda 201 (en lugar de 202); verificar con una prueba de contrato del 201 y de los errores `VERIFICATION_REQUEST_ACTIVE` y `VALIDATION_FAILED`
- [x] 4.2 Paginar `GET /api/admin/company-verifications/pending` y `GET /api/admin/accounts` con `PageResponse`, orden por defecto y lista blanca, y hacer que `PATCH` de revisión devuelva `ApiResponse<CompanyVerificationResponse>`; verificar con pruebas de contrato de la forma paginada, de una página vacía y de `VERIFICATION_REQUEST_NOT_PENDING` y `REJECTION_REASON_REQUIRED`
- [x] 4.3 Cambiar `AccountAdministrationService` para que sus consultas reciban `Pageable` en el repositorio; verificar con `AccountAdministrationServiceTest` y `AdminAccountQueryTest` actualizados
- [x] 4.4 Documentar las respuestas y el orden de esos listados en `docs/api.md`; verificar que coinciden con las listas blancas del código

## 5. Ofertas y categorías (backend)

- [x] 5.1 Hacer que `OfferController` devuelva `ApiResponse` (`search` con `PageResponse`, `create` con 201, `update`, `close`, `publicOffer`) y paginar `GET /api/offers/mine`; verificar con pruebas de contrato de cada forma, de `OFFER_NOT_FOUND` (404) y de `SALARY_RANGE_INVALID` (400)
- [x] 5.2 Paginar `GET /api/categories` y `GET /api/admin/categories`, hacer que `POST /api/admin/categories` responda 201 y que `PATCH .../deactivate` devuelva `ApiResponse<AdminCategoryResponse>`; verificar con pruebas de contrato, incluida `GET /api/categories?size=100` con todas las categorías activas y `CATEGORY_ALREADY_EXISTS` (409)
- [x] 5.3 Paginar `GET /api/admin/offers/pending` y hacer que `PATCH .../review` devuelva `ApiResponse<OfferResponse>` con el estado actualizado (el servicio deja de ser `void`); verificar con `OfferServiceTest` actualizado y pruebas de contrato del éxito, de la lista vacía y de `OFFER_NOT_FOUND`
- [x] 5.4 Adaptar `OfferService` y `OfferCategoryService` para devolver `Page` desde el repositorio con el orden por defecto; verificar con `OfferServiceTest` y `OfferCategoryServiceTest` actualizados que dos páginas consecutivas no repiten elementos
- [x] 5.5 Documentar las respuestas y el orden de esos endpoints en `docs/api.md`; verificar que coinciden con las listas blancas del código

## 6. Postulaciones y perfiles (backend)

- [ ] 6.1 Hacer que `JobApplicationController` devuelva `ApiResponse` (`apply` con 201, `updateStatus`, `contact`) y paginar `GET /api/applications/mine`; verificar con pruebas de contrato de cada forma y de `ALREADY_APPLIED` (409) y `APPLICATION_NOT_FOUND` (404)
- [ ] 6.2 Paginar `GET /api/offers/{offerId}/applications` y adaptar `JobApplicationService` para consultar por `Pageable`; verificar con `JobApplicationServiceTest` actualizado y una prueba de contrato de la forma paginada y de una oferta ajena
- [ ] 6.3 Hacer que `JobSeekerProfileController` devuelva `ApiResponse` (`search` con `PageResponse`, `me`, `save`); verificar con pruebas de contrato y con `JobSeekerProfileServiceTest`
- [ ] 6.4 Documentar las respuestas y el orden de esos endpoints en `docs/api.md`; verificar que coinciden con las listas blancas del código

## 7. Moderación, reportes y apelaciones (backend)

- [ ] 7.1 Hacer que `POST /api/reports` y `POST /api/appeals` respondan 201 con `ApiResponse` (corrige el 200 de apelaciones) y paginar `GET /api/notifications/mine`; verificar con pruebas de contrato del 201 y de los errores de cada uno
- [ ] 7.2 Cambiar `moderateOffer`, `suspend`, `restore` y `resolveReport` en `ModerationService` y `AdminModerationController` para que dejen de ser `void` y devuelvan la oferta, la cuenta o el reporte actualizado en `ApiResponse`; verificar con `ModerationServiceTest` actualizado y pruebas de contrato del éxito, de 404 y de los 409 por estado inválido
- [ ] 7.3 Paginar `GET /api/admin/reports`, `GET /api/admin/appeals/queue` y `GET /api/admin/actions` con `PageResponse` y orden por defecto (colas ascendentes por fecha, historial descendente); verificar con pruebas de contrato de la forma paginada y de que el historial ya no entrega todo de una vez
- [ ] 7.4 Reemplazar la agregación en memoria de `ReportService.reviewQueue` por una consulta agrupada con conteo y paginar `GET /api/admin/reports/queue`; verificar con `ReportServiceTest` actualizado que el conteo por objetivo, el umbral de revisión y el total de páginas son correctos
- [ ] 7.5 Unificar los tipos de los DTO de moderación: `targetId` numérico en `ModerationActionResponse`, `ModerationAppealResponse` y `ModerationNoticeResponse`; `status` de apelación, `targetType` y `action` como enums; `actorId` como texto; antes de implementarlo, comprobar con una consulta de solo lectura que no hay valores históricos fuera del enum; verificar con pruebas de contrato de los tipos y con `ModerationServiceTest`
- [ ] 7.6 Documentar las respuestas, los tipos y el orden de esos endpoints en `docs/api.md`; verificar que coinciden con los DTO y las listas blancas del código

## 8. Salud y cumplimiento verificable

- [ ] 8.1 Hacer que `PublicHealthController` devuelva `ApiResponse<HealthResponse>`; verificar con `WebSecurityConfigTest` actualizado que `/api/public/health` responde 200 con el sobre
- [ ] 8.2 Crear la prueba de cobertura que recorre los handlers de la aplicación completa (`RequestMappingHandlerMapping`) y falla si alguno no devuelve `ApiResponse<…>` ni `ResponseEntity<ApiResponse<…>>`; verificar que pasa, y que falla al añadir temporalmente un handler que devuelve otro tipo
- [ ] 8.3 Crear la prueba de forma por tipo de respuesta (recurso, colección, creación, acción de estado, acción sin resultado, error, 401 y 403) que verifica el estado de la cabecera y los seis campos; verificar que pasa con `./mvnw test` y que ningún controlador conserva `Page<`, `List<`, `void` ni `MessageResponse`

## 9. Frontend: sobre y errores

- [ ] 9.1 Crear los modelos `ApiResponse<T>` y `Page<T>` (con `page` anidado) y hacer que `ApiHttpService` desenvuelva `data` de cada respuesta, de modo que los servicios sigan devolviendo `Observable<T>`; verificar con su spec que `get`, `post`, `put`, `patch` y `delete` entregan `data` y que una acción sin resultado entrega `null`
- [ ] 9.2 Añadir en `ApiHttpService` el helper `getAllPages` que recorre las páginas con `size=100` hasta `totalPages` con un máximo de páginas; verificar con su spec que junta todas las páginas, que se detiene en la última y que respeta el máximo
- [ ] 9.3 Hacer que `api-error.interceptor` y `ApiFailure` lean `code`, `msg`, `details[].msg` y `path` del sobre; verificar con `api-error.interceptor.spec.ts` actualizado que un 409 con `code`, un 400 con `details`, un fallo de red y un cuerpo sin la forma esperada producen el `ApiFailure` correcto

## 10. Frontend: servicios y pantallas

- [ ] 10.1 Alinear los modelos y servicios de `core/offers`, `core/applications` y `core/auth` con los DTO nuevos (`Page<T>` en lugar de `PagedResult`, `register` solo con `status`, `logout` y verificaciones sin `message`, `me` con `id` y `roles`) y usar `getAllPages` donde la pantalla muestra la lista completa; verificar con los specs de servicios y `ng build` sin errores de tipos
- [ ] 10.2 Alinear `core/admin` con los DTO nuevos (acciones de estado que devuelven el recurso, listados paginados con `getAllPages`) y hacer que las pantallas de administración actualicen su lista con el recurso devuelto; verificar con los specs de las pantallas de ofertas, reportes, usuarios y categorías
- [ ] 10.3 Sustituir en las pantallas los textos de éxito que venían del servidor (`message`) por copy propio y leer el rol y el id desde `GET /api/me` en lugar de decodificar el token donde aplique; verificar con los specs de `register`, `login`, `account` y `company-verification` y que `ng test` pasa por completo

## 11. Script de extremo a extremo y configuración

- [ ] 11.1 Adaptar `Invoke-Api` de `scripts/e2e-api.ps1` para leer `data` del sobre y verificar el estado de la cabecera, y ajustar las aserciones de los listados al cuerpo paginado; verificar ejecutando el script contra el stack de Compose
- [ ] 11.2 Actualizar el bloque de contrato y las reglas de `design` y `tasks` de `openspec/config.yaml` (sobre único, acciones sin resultado con `200` y `data` nulo, colecciones siempre paginadas) y retirar el texto "hasta que estén archivados"; verificar releyendo el bloque contra el spec `api-contract`
- [ ] 11.3 Actualizar `docs/orden-de-implementacion.md` (estado de U1 archivado y alcance final de U2); verificar que el estado y las dependencias coinciden con `openspec list`

## 12. Verificación integral

- [ ] 12.1 Ejecutar la suite completa del backend (`./mvnw test`) y la del frontend (`ng test` y `ng build`); verificar que pasan sin pruebas omitidas
- [ ] 12.2 Levantar el stack con Compose y recorrer el flujo completo (registro, verificación, publicación, postulación, moderación) con el script de extremo a extremo; verificar que no hay 500 ni formas distintas del sobre
- [ ] 12.3 Buscar en el código que no queden `MessageResponse`, `ApiErrorResponse`, `PagedResult`, retornos `void` en acciones de estado ni controladores sin `ApiResponse`; verificar que `/api/public/health` responde 200 para el health check de Render

## Workflow follow-up

- Archivar el change con `/opsx:archive standardize-api-responses` cuando la revisión del proyecto esté satisfecha.
- Verificar que `openspec/specs/api-contract/spec.md` contiene el sobre de éxito y de error tras el archivo.
