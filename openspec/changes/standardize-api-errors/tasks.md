# Tasks

## 1. Base del contrato de errores

- [x] 1.1 Crear el paquete `common.error` con `ErrorCode` (estado, mensaje en español y `code` = nombre de la constante), `ApiException` (con `details` opcional) y `ApiErrorDetail { field, code, message }`; verificar con una prueba unitaria que cada `ErrorCode` tiene estado y mensaje no vacíos y que los nombres son únicos y en MAYÚSCULAS_CON_GUION_BAJO
- [x] 1.2 Mover `ApiErrorResponse` a `common.error` con los campos `{ timestamp, status, error, code, message, path, details }` y crear `ApiErrorFactory` (usa el `Clock` del proyecto); verificar con una prueba unitaria que `details` nunca es `null` y que `timestamp` sale en ISO-8601 UTC
- [x] 1.3 Hacer que `SecurityErrorWriter` delegue en `ApiErrorFactory`, con `Content-Type` `application/json;charset=UTF-8` y los códigos `UNAUTHENTICATED` y `ACCESS_DENIED`; verificar con `WebSecurityConfigTest` actualizado que 401 y 403 traen la forma única
- [x] 1.4 Crear el `@RestControllerAdvice` global que extiende `ResponseEntityExceptionHandler` con manejadores para `ApiException`, `MethodArgumentNotValidException`, `HandlerMethodValidationException`, `AccessDeniedException` y `Exception` (500 genérico con `log.error`); sobrescribir `handleExceptionInternal` para que el `message` nunca salga de la excepción del framework; verificar con la prueba de contrato de la sección 2
- [x] 1.5 Reemplazar el `ErrorController` por defecto por uno que use `ApiErrorFactory` para los errores que no pasan por MVC y confirmar que la ruta inexistente responde 404 `RESOURCE_NOT_FOUND`; verificar con una prueba que una ruta inexistente y un método no soportado devuelven la forma única

## 2. Pruebas de contrato de errores

- [x] 2.1 Escribir una prueba de contrato (`MockMvc` o `@SpringBootTest`) por familia de error que verifique estado, `code` y todos los campos del cuerpo: validación con `details` por campo (`POST /api/auth/register` con `{}`), JSON malformado, tipo inválido en la ruta, parámetro obligatorio ausente, 401, 403, 404 de ruta, 405, 415, 409 y 500; verificar que pasa en `./mvnw test`
- [x] 2.2 Añadir una prueba del 500 que provoque una excepción con un texto sensible y compruebe que ni `message` ni `details` lo contienen y que el log sí registra la traza

## 3. Entradas inválidas: paginación y orden

- [x] 3.1 Implementar la validación de `page` y `size` (enteros, `page >= 0`, `size >= 1`, recorte de `size` a 100) para todos los endpoints con `Pageable`; verificar con pruebas de `page=-1`, `size=0`, `size=abc` (400 `INVALID_PARAMETER` con el parámetro en `details`) y `size=500` (200 con 100 elementos)
- [x] 3.2 Declarar la lista blanca de propiedades ordenables en `OfferController` y `JobSeekerProfileController`, y traducir `PropertyReferenceException` e `InvalidDataAccessApiUsageException` por propiedad desconocida a `INVALID_PARAMETER`; verificar con `GET /api/offers?sort=zzz` (400, no 500), un `sort` permitido (200) y el mismo caso en `/api/profiles`
- [x] 3.3 Documentar los parámetros de paginación y orden válidos en `docs/api.md` y verificar que coinciden con las listas blancas del código

## 4. Migración del módulo `auth`

- [x] 4.1 Reemplazar los `ResponseStatusException` de `AccountAuthService`, `PhoneVerificationService`, `CompanyVerificationService` y `InvalidRefreshTokenException`/`TokenSessionService` por `ApiException` con su `ErrorCode` (`PHONE_ALREADY_REGISTERED`, `INVALID_CREDENTIALS`, `VERIFICATION_CODE_INVALID`, `VERIFICATION_RESEND_WAIT`, `VERIFICATION_RESEND_LIMIT`, `INVALID_REFRESH_TOKEN`, `ACCOUNT_NOT_FOUND`, etc.); verificar que cada servicio lanza el `code` esperado en `AccountAuthServiceTest`, `PhoneVerificationServiceTest`, `CompanyVerificationServiceTest` y `TokenSessionServiceTest` actualizados
- [x] 4.2 Reemplazar `noRollbackFor = ResponseStatusException.class` y `noRollbackFor = InvalidRefreshTokenException.class` por `ApiException.class` y el `catch (ResponseStatusException)` de `AccountAuthService` por `catch (ApiException)`; verificar con una prueba que el contador de intentos fallidos y la revocación de refresh tokens siguen confirmándose tras el error
- [x] 4.3 Añadir pruebas de contrato HTTP de los endpoints `/api/auth/**` y `/api/me/**` que verifiquen estado y `code` de cada error posible (409 teléfono repetido, 401 credenciales, 400 código inválido, 429 reenvíos, 401 refresh inválido)

## 5. Migración de ofertas, categorías y perfiles

- [x] 5.1 Reemplazar los `ResponseStatusException` de `OfferService`, `OfferCategoryService` y `JobSeekerProfileService` por `ApiException` (`OFFER_NOT_FOUND`, `CATEGORY_NOT_FOUND`, `CATEGORY_ALREADY_EXISTS`, `OFFER_NOT_EDITABLE`, `CATEGORY_UNAVAILABLE`, `SALARY_RANGE_INVALID`, `ACCOUNT_NOT_ELIGIBLE`, etc.); verificar con `OfferServiceTest` y las pruebas de categorías y perfiles actualizadas
- [x] 5.2 Añadir pruebas de contrato HTTP de `/api/offers/**`, `/api/categories/**` y `/api/profiles/**` con estado y `code` de cada error posible

## 6. Migración de postulaciones

- [x] 6.1 Reemplazar los `ResponseStatusException` de `JobApplicationService` por `ApiException` (`ALREADY_APPLIED`, `CANNOT_APPLY_TO_OWN_OFFER`, `OFFER_NOT_AVAILABLE`, `APPLICATION_NOT_FOUND`, `VERIFIED_COMPANY_REQUIRED`, etc.) y traducir la `IllegalStateException` de dominio a un `ErrorCode` explícito sin copiar `getMessage()`; verificar con `JobApplicationServiceTest` actualizado
- [x] 6.2 Añadir pruebas de contrato HTTP de `/api/applications/**` y `/api/offers/{id}/applications` con estado y `code` de cada error posible

## 7. Migración de moderación

- [x] 7.1 Reemplazar los `ResponseStatusException` de `ModerationService` y `ReportService` (incluido el helper `notFound`) por `ApiException` (`REPORT_NOT_FOUND`, `APPEAL_NOT_FOUND`, `REPORT_ALREADY_OPEN`, `CANNOT_REPORT_OWN_ACCOUNT`, `REASON_REQUIRED`, `LAST_ACTIVE_ADMIN`, `ADMIN_SUSPENSION_FORBIDDEN`, etc.); verificar con `ModerationServiceTest`, `ReportServiceTest` y `AdministratorSuspensionConcurrencyTest` actualizados
- [x] 7.2 Añadir pruebas de contrato HTTP de `/api/reports` y `/api/admin/**` con estado y `code` de cada error posible
- [x] 7.3 Verificar con `grep -r ResponseStatusException backend/src/main` que no queda ningún uso y añadir la comprobación como prueba que falle si reaparece

## 8. Frontend

- [x] 8.1 Extender `ApiFailure` con `code` y `details` y hacer que `api-error.interceptor.ts` los lea del cuerpo, conservando el texto para `status 0` y el mensaje genérico para cuerpos sin la forma esperada; verificar con `api-error.interceptor.spec.ts` actualizado (error con `code` y `details`, error sin `code`, `status 0`, cuerpo HTML)
- [x] 8.2 Revisar los servicios y componentes que construyen mensajes a partir del error y ajustarlos al nuevo `ApiFailure`; verificar con `ng test` y `ng build` sin errores

## 9. Documentación e integración

- [x] 9.1 Reescribir la frase de errores de la introducción de `docs/api.md` y añadir la sección "Errores" con el cuerpo, el catálogo completo de `code` con su estado HTTP y las reglas de entradas inválidas; verificar que cada `ErrorCode` aparece en la tabla (la prueba de la tarea 1.1 o un script compara ambos)
- [x] 9.2 Ejecutar la suite completa del backend y del frontend y recorrer en Compose el registro con teléfono repetido, el login inválido y `GET /api/offers?sort=zzz`; verificar que la interfaz muestra el mensaje en español del backend y que ninguna respuesta de error conserva la forma anterior

## Workflow follow-up

- Archivar el change antes de implementar `standardize-api-responses`, que completa el spec `api-contract`.
