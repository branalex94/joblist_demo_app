# Proposal

## Why

El frontend no puede saber qué falló. Una auditoría del backend en ejecución (2026-11-14) encontró que los errores no tienen un contrato único:

- **El mensaje nunca llega al cliente** en los errores de controladores y servicios. Hay 71 `ResponseStatusException` con razones útiles (`Phone is already registered`, `Verification code resend limit reached`), pero `server.error.include-message=never` las oculta: un 409 al registrar llega como `{"timestamp","status":409,"error":"Conflict","path"}`.
- **Hay dos formas de error.** Spring por defecto devuelve `{timestamp, status, error, path}` (sin `message`); los filtros de seguridad devuelven `{timestamp, status, error, message, path}`. Difieren además en la precisión del `timestamp` (`…00.404Z` frente a `…00.650185790Z`) y en el `Content-Type` (`application/json` frente a `application/json;charset=UTF-8`).
- **El mismo código HTTP cambia de forma según quién lo emite:** un 401 sin token trae `message`; un 401 de login mal hecho, no. Igual con el 403.
- **Los errores de validación no dicen qué campo falló.** Un `POST /auth/register` con `{}`, un JSON malformado y un tipo inválido en la ruta dan el mismo 400 sin pistas.
- **Entradas inválidas que terminan en 500:** `GET /api/offers?sort=zzz` lanza una excepción de Hibernate y responde 500.
- **No hay un código de error estable.** El frontend solo recibe la frase del estado HTTP.

Consecuencia visible: `api-error.interceptor.ts` lee `body.message` y, al no existir, muestra "Ocurrió un error al procesar la solicitud." para casi cualquier error de negocio. No existe ningún `@ControllerAdvice`.

Cada pantalla nueva se construirá sobre este contrato, por eso es urgente resolverlo antes de seguir con las interfaces.

## Decisiones confirmadas

- El contrato de errores debe cumplirlo **todo endpoint existente y nuevo**; queda declarado como regla en `openspec/config.yaml`.
- Se crea la capability `api-contract` como fuente normativa del contrato (la completa `standardize-api-responses`).

## What Changes

- **Un solo cuerpo de error** para todo fallo (de controlador, de validación, de seguridad o inesperado):
  `{ timestamp, status, error, code, message, path, details }`, con `timestamp` en ISO-8601 UTC, `Content-Type` `application/json;charset=UTF-8` y `details` como lista de `{ field, code, message }` en los 400 de validación (vacía en el resto).
- **Código estable `code`** en MAYÚSCULAS_CON_GUION_BAJO (por ejemplo `PHONE_ALREADY_REGISTERED`, `VERIFICATION_RESEND_LIMIT`, `VALIDATION_FAILED`, `INTERNAL_ERROR`), definido en un catálogo único en el backend y documentado en `docs/api.md`.
- **Manejo global:** un `@RestControllerAdvice` que cubre las excepciones de MVC (cuerpo ilegible, tipo inválido, parámetro faltante, método o `Content-Type` no soportados, ruta inexistente), la validación de `@Valid`, las excepciones de dominio, los accesos denegados y cualquier error inesperado.
- **Los filtros de seguridad (401/403) usan el mismo cuerpo**, mediante el mismo constructor de errores que el manejador global.
- **Excepción de dominio con código** que reemplaza el uso directo de `ResponseStatusException` en los servicios (hoy 71 usos), de modo que cada error de negocio declare su estado, su `code` y su mensaje.
- **Entradas inválidas responden 400, nunca 500:** orden o paginación desconocidos o inválidos, además de los errores de formato ya mencionados.
- **Los 500 no exponen detalles internos:** `code = INTERNAL_ERROR` y un mensaje genérico; el detalle va solo al log.
- **Frontend:** `api-error.interceptor.ts` y `ApiFailure` pasan a leer `code` y `details`; las pantallas pueden ramificar por `code` y mostrar errores por campo. Se conservan los mensajes de respaldo para fallos de red (`status 0`).
- **Documentación:** sección "Errores" en `docs/api.md` con el cuerpo, el catálogo de códigos y los estados HTTP.
- **Pruebas de contrato:** una prueba por tipo de error (validación, JSON malformado, tipo inválido, 401, 403, 404, 405, 415, 409, 500) que verifica la misma forma de cuerpo, y pruebas de que los servicios lanzan el código esperado.

## Capabilities

### New Capabilities

- `api-contract`: contrato uniforme de la API; en este change, el contrato de errores (cuerpo, códigos estables, estados HTTP y entradas inválidas).

### Modified Capabilities

Ninguna.

## Impact

- Backend: paquete `security` (`ApiErrorResponse`, `SecurityErrorWriter`), nuevo manejador global y catálogo de códigos, y todos los servicios que lanzan `ResponseStatusException` (auth, moderation, offers, applications, profiles), con sus pruebas.
- Frontend: `core/http/api-error.interceptor.ts`, `api-failure.ts` y los servicios que construyan mensajes a partir del error.
- Documentación: `docs/api.md`.
- **BREAKING** para cualquier cliente que dependa de la forma anterior del error; hoy solo lo consume el frontend de este repositorio, así que backend y frontend se despliegan juntos.
- Es la base de `standardize-api-responses`, que debe implementarse después.

## Configuración para producción

No requiere variables nuevas. `server.error.include-message=never` se mantiene para el manejador por defecto; los mensajes del contrato salen del catálogo y nunca del mensaje de una excepción de framework.

## Pendientes

- **Idioma del `message`:** hoy las razones están en inglés y la interfaz es en español. Propuesta: `message` en español, y el frontend usa su propio texto para los `code` que conozca.
- **Identificador de correlación** (`traceId`) en los 500 para que soporte pueda cruzar el error con el log.
- **Paginación inválida:** `page=-1` y `size=abc` hoy se ignoran con 200; propuesta: 400. ¿`size` mayor al máximo se rechaza o se recorta (hoy se recorta a 100 sin avisar)?
- **Alcance de la migración de los 71 usos:** se propone hacerla completa en este change, por secciones por módulo, para que no queden dos estilos.
