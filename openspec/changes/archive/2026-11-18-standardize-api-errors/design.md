# Design

## Context

Estado observado en el backend (Spring Boot, `co.brandon.bolsatrabajo`):

- No existe ningún `@ControllerAdvice`. Los errores de servicios son `ResponseStatusException` (71 usos en `applications`, `auth`, `moderation`, `offers`, `profiles`, más `InvalidRefreshTokenException`, que la extiende) y `server.error.include-message=never` oculta su razón.
- La capa de seguridad ya tiene su propio cuerpo: `security/ApiErrorResponse` (sin `code` ni `details`) y `SecurityErrorWriter`, usado por `WebSecurityConfig` en `authenticationEntryPoint` y `accessDeniedHandler`.
- Hay lógica que depende del tipo de excepción: `@Transactional(noRollbackFor = ResponseStatusException.class)` en `PhoneVerificationService`, `noRollbackFor = InvalidRefreshTokenException.class` en `TokenSessionService`, y un `catch (ResponseStatusException)` en `AccountAuthService`. `JobApplicationService` convierte el mensaje de una `IllegalStateException` de dominio en un 409.
- Los listados usan `Pageable` de Spring Data (`OfferController`, `JobSeekerProfileController`); el resolutor ignora en silencio `page`/`size` inválidos y un `sort` desconocido llega hasta Hibernate y termina en 500.
- Frontend: `core/http/api-error.interceptor.ts` solo lee `body.message`; `ApiFailure` guarda `message`, `status` y `path`.

Motivación y alcance: ver `proposal.md`. Los requisitos están en el spec `api-contract`.

## Goals / Non-Goals

**Goals:**
- Un único constructor del cuerpo de error usado por el manejador global y por los filtros de seguridad.
- Un catálogo de códigos centralizado y estable, del que sale también el estado HTTP y el mensaje.
- Migrar los 71 usos de `ResponseStatusException` en este change, sin dejar dos estilos.
- Que el frontend pueda ramificar por `code` y mostrar errores por campo.

**Non-Goals:**
- Las respuestas exitosas (paginación estable, 201/204): las cubre `standardize-api-responses`.
- `traceId` en los 500: se difiere. El 500 queda con `code` y mensaje genéricos y el detalle en el log. Añadir un campo al cuerpo obliga a cambiar el contrato en `config.yaml` y en el spec; se hará si soporte lo pide.
- Internacionalización: `message` se emite en español y no varía por idioma del cliente.
- Cambiar reglas de negocio: solo cambia cómo se reporta cada fallo.

## Decisions

### 1. Catálogo como `enum ErrorCode` y excepción `ApiException`
`ErrorCode` define, por constante, el `HttpStatus` y el mensaje por defecto en español; el `code` público es el nombre de la constante. `ApiException extends RuntimeException` lleva un `ErrorCode`, un mensaje opcional que lo sustituye y, para validación, la lista de `details`. Se coloca en un paquete común nuevo (`common.error`), no en `security`, porque lo usan todos los módulos.

- *Alternativa: una subclase por error.* Descartada: más de 40 clases sin ganancia; el enum es un único lugar para revisar el catálogo y generar `docs/api.md`.
- *Alternativa: dejar `ResponseStatusException` y mapear por mensaje.* Descartada: frágil, ata el `code` al texto.
- Códigos iniciales (se completa al migrar cada módulo): `UNAUTHENTICATED`, `ACCESS_DENIED`, `INVALID_CREDENTIALS`, `INVALID_REFRESH_TOKEN`, `VALIDATION_FAILED`, `MALFORMED_REQUEST`, `INVALID_PARAMETER`, `RESOURCE_NOT_FOUND`, `METHOD_NOT_ALLOWED`, `UNSUPPORTED_MEDIA_TYPE`, `INTERNAL_ERROR`, y los de dominio: `PHONE_ALREADY_REGISTERED`, `VERIFICATION_CODE_INVALID`, `VERIFICATION_RESEND_LIMIT`, `VERIFICATION_RESEND_WAIT`, `ACCOUNT_NOT_FOUND`, `OFFER_NOT_FOUND`, `APPLICATION_NOT_FOUND`, `ALREADY_APPLIED`, `OFFER_NOT_AVAILABLE`, `CANNOT_APPLY_TO_OWN_OFFER`, `REPORT_ALREADY_OPEN`, `CATEGORY_NOT_FOUND`, `CATEGORY_ALREADY_EXISTS`, `LAST_ACTIVE_ADMIN`, etc. Un mismo texto "Account not found" que hoy aparece 14 veces pasa a un solo `ACCOUNT_NOT_FOUND`.

### 2. Un solo constructor del cuerpo: `ApiErrorFactory`
Un componente construye `ApiErrorResponse(timestamp, status, error, code, message, path, details)` a partir de `ErrorCode`/`ApiException` y de la petición, usando el `Clock` del proyecto para `timestamp` (ISO-8601 UTC). `SecurityErrorWriter` pasa a delegar en él, así que 401/403 de los filtros y los errores del manejador global comparten forma por construcción. `ApiErrorResponse` se mueve a `common.error` y gana `code` y `details`; `details` nunca es `null`.

- *Alternativa: dos constructores (uno MVC y uno de filtros).* Descartada: es justo la divergencia que se corrige.

### 3. `@RestControllerAdvice` global que extiende `ResponseEntityExceptionHandler`
Extender la clase base de Spring cubre de una vez las excepciones de MVC (cuerpo ilegible, tipo inválido, parámetro faltante, método y `Content-Type` no soportados, ruta inexistente) y se sobrescribe `handleExceptionInternal` para emitir siempre el cuerpo único. Manejadores propios: `ApiException`, `MethodArgumentNotValidException` y `HandlerMethodValidationException` (a `VALIDATION_FAILED` con `details`), `AccessDeniedException` (a `ACCESS_DENIED`) y un `Exception` final (a `INTERNAL_ERROR`, registrando la traza completa con `log.error`).

- Para que la ruta inexistente llegue al manejador (y no a la página de error por defecto), se activa `spring.mvc.throw-exception-if-no-handler-found` y `spring.web.resources.add-mappings=false` solo si la comprobación de la ruta estática del proyecto lo permite; si Spring ya lanza `NoResourceFoundException`, se maneja esa.
- El `message` de las excepciones de framework **nunca** se copia: sale del catálogo. `details` de validación toma `field` del campo y `message` del texto de la restricción en español.
- `code` por campo en `details`: el nombre de la anotación (`NotBlank`, `Size`, `Pattern`, …) en MAYÚSCULAS_CON_GUION_BAJO (`NOT_BLANK`, `SIZE`, `PATTERN`).
- Los errores que ocurren antes de MVC (filtros, `/error` del contenedor) siguen cubiertos: seguridad por 401/403 de los filtros; el resto cae en el `ErrorController` por defecto, que se reemplaza por uno que usa la fábrica, de modo que ningún camino devuelve la forma antigua.

### 4. Entradas inválidas: paginación y orden
- **Paginación:** un `HandlerInterceptor` (o un `PageableHandlerMethodArgumentResolverCustomizer` equivalente) valida `page` y `size` cuando están presentes: enteros, `page >= 0`, `size >= 1`; si no, `ApiException(INVALID_PARAMETER)` con el parámetro en `details`. `size` mayor a 100 se recorta a 100 (comportamiento actual, ahora documentado y especificado) en lugar de rechazarse.
- **Orden:** cada listado declara una lista blanca de propiedades ordenables (por ejemplo `createdAt`, `title`) y un `sort` fuera de ella produce `INVALID_PARAMETER`. Es más seguro que traducir la excepción de Hibernate porque además impide ordenar por columnas internas. Como red de seguridad, el manejador global también traduce `PropertyReferenceException` y `InvalidDataAccessApiUsageException` cuya causa sea una propiedad desconocida.

- *Alternativa: solo traducir la excepción de Hibernate.* Descartada como solución única: deja ordenar por cualquier campo de la entidad.

### 5. Migración de la lógica que depende del tipo de excepción
- `noRollbackFor = ResponseStatusException.class` se reemplaza por `noRollbackFor = ApiException.class`, y `noRollbackFor = InvalidRefreshTokenException.class` por la misma clase o por `ApiException.class`. El comportamiento transaccional debe quedar idéntico (los intentos fallidos y la revocación de tokens se siguen confirmando).
- `InvalidRefreshTokenException` se reemplaza por `new ApiException(INVALID_REFRESH_TOKEN)`; si se prefiere conservar la clase, extiende `ApiException`.
- `JobApplicationService`: el `catch` de la `IllegalStateException` del dominio traduce a un `ErrorCode` explícito en lugar de copiar `getMessage()`.
- `AccountAuthService`: su `catch (ResponseStatusException)` pasa a `catch (ApiException)` filtrando por `code`.
- Una prueba de arquitectura (o `grep` en CI/tarea) comprueba que no quede `ResponseStatusException` en `src/main`.

### 6. Frontend
`ApiFailure` añade `code?: string` y `details: ApiErrorDetail[]` (`{ field, code, message }`). El interceptor las lee del cuerpo y conserva los respaldos: `status 0` mantiene su texto de red y un cuerpo sin forma reconocida (por ejemplo una página HTML de Nginx) usa el mensaje genérico. Las pantallas existentes siguen mostrando `failure.message`, que ahora llega en español desde el backend; mostrar errores por campo en cada formulario queda para los changes que construyen esas pantallas.

### 7. Idioma
`message` en español, alineado con la interfaz. Las razones actuales en inglés solo existen en el código y las pruebas, así que el cambio de idioma se resuelve junto con la migración. Las pruebas comparan `code`, no el texto.

## Risks / Trade-offs

- [Migrar 71 usos puede cambiar el estado HTTP de algún caso por error] → Cada módulo se migra en su propia sección de `tasks.md` con una prueba que fija estado y `code` antes de borrar el uso viejo; el estado HTTP actual se conserva salvo los casos de entrada inválida que hoy dan 500.
- [Cambiar `noRollbackFor` rompe la persistencia de intentos fallidos] → Las pruebas existentes de `PhoneVerificationService` y `TokenSessionService` deben seguir pasando; añadir una que compruebe que el contador de intentos se confirma tras un error.
- [Extender `ResponseEntityExceptionHandler` maneja más excepciones de las listadas] → Es deseable (todas pasan por el cuerpo único); la prueba de contrato cubre un representante de cada familia.
- [El `Exception` global podría tragarse errores que antes fallaban ruidosamente en pruebas] → Se registra siempre con `log.error` y la prueba de 500 verifica que el cuerpo no filtra el texto de la excepción.
- [Cambio rompedor para clientes que lean la forma antigua] → Solo la consume este frontend; se despliegan juntos (ver `proposal.md`).
- [Las listas blancas de `sort` pueden quedar desactualizadas al añadir campos] → Se declaran junto a cada controlador y la prueba de contrato de cada listado verifica un `sort` permitido y uno inválido.
