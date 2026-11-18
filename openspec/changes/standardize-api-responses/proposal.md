# Proposal

## Why

Las respuestas de la API no siguen una regla común, así que el frontend tiene que adivinar la forma de cada consulta, de cada acción y, hasta ahora, de cada error. La auditoría del backend en ejecución (2026-11-14) encontró:

- **La paginación serializa `PageImpl` tal cual.** Spring lo advierte en el log: *"Serializing PageImpl instances as-is is not supported, meaning that there is no guarantee about the stability of the resulting JSON structure!"*. Devuelve además `pageable`, `sort`, `empty`, `first`, `last`… redundantes. El frontend solo declara 5 campos (`PagedResult`).
- **Colecciones con formas distintas:** `GET /offers` y `GET /profiles` devuelven `Page`; los otros ~12 listados devuelven un arreglo sin paginar, y `GET /admin/actions` entrega todo el historial.
- **Cuerpos vacíos:** 6 endpoints `void` responden `200` sin cuerpo (moderar oferta, suspender, restaurar cuenta, resolver reporte, desactivar categoría, revisar oferta), mientras otros devuelven la entidad actualizada o `{ "message": … }`.
- **Códigos de creación incoherentes:** `201` en registro, postulaciones, reportes y ofertas; `202` en la verificación de empresa; `200` aunque crean, en `POST /appeals` y `POST /admin/categories`.
- **Tipos y nombres que cambian para lo mismo:** `targetId` es `long` en reportes y `String` en historial, apelaciones y avisos; `status` es enum casi siempre, pero `String` en `ModerationAppealResponse`; `RegisterAccountResponse` repite `message` más `status`.
- **`GET /api/me` no devuelve ni el id ni los roles:** el frontend debe decodificar el JWT para conocer el rol.
- **El éxito y el error tienen formas distintas:** `standardize-api-errors` unificó el error como cuerpo plano, pero el éxito sigue siendo el recurso directo, un arreglo, un `{ message }` o nada. El frontend necesita dos rutas de lectura según el resultado.

## Decisiones confirmadas

- El contrato debe cumplirlo **todo endpoint existente y nuevo**; queda declarado como regla en `openspec/config.yaml`.
- **Un solo sobre para todo:** toda respuesta, de éxito o de error, es `ApiResponse<T>` con los campos `data`, `code`, `msg`, `details`, `timestamp` y `path`. Los seis campos están siempre presentes; solo cambia su contenido.
- **El estado vive solo en la cabecera HTTP.** El cuerpo no lleva `statusCode`, `status` ni `error`: no hay dos fuentes de verdad.
- **Éxito:** `code` siempre `"OK"`, `details` vacío, `msg` es un texto descriptivo (el frontend no depende de él para su copy). No hay códigos por acción.
- **Error:** mismo sobre con `data: null`, `code` tomado del catálogo `ErrorCode` y `details` con `{ field, code, msg }` en los 400 de validación. El `code` es el eje del manejo de errores del frontend, y la tabla enumerada de códigos se documenta en `docs/api.md` a partir del enum.
- **Acciones de estado:** cambian un recurso existente y responden `200` con el mismo DTO que devuelve su `GET`. Los 6 endpoints `void` dejan de serlo.
- **Acciones sin resultado:** responden `200` con `data: null`. **Desaparece el `204`** y el DTO `MessageResponse`.
- **Creación:** todo `POST` que crea un recurso responde `201` con el recurso en `data`. `login` y `refresh` emiten un resultado sin crear un recurso direccionable y responden `200`.
- **Colecciones:** **todas** se paginan, sin excepción, con el cuerpo anidado `data: { content, page: { size, number, totalElements, totalPages } }`, incluido el catálogo de categorías (con `size` de hasta 100, que el frontend pide completo). La paginación por cursor para colecciones muy grandes se explora en un change posterior y queda fuera de este.
- **Tipado explícito:** cada método de controlador declara `ApiResponse<T>` en su firma; no se envuelve automáticamente. Una prueba de contrato falla si algún controlador devuelve otra forma.
- **Un solo change:** el sobre para éxito y error se entrega junto, con las tareas del error primero, para que el frontend se rompa una sola vez.

## What Changes

- **Sobre único `ApiResponse<T>`** para todos los endpoints, con los seis campos siempre presentes y el estado solo en la cabecera.
- **Migración del error al sobre** (**BREAKING** respecto del cuerpo plano de `standardize-api-errors`): `ApiErrorResponse`, `ApiErrorFactory`, `GlobalExceptionHandler`, `ApiErrorController` y los manejadores de seguridad emiten `ApiResponse` con `data: null`. Los campos `status` y `error` se retiran del cuerpo, `message` pasa a `msg` y `details` pasa a `{ field, code, msg }`.
- **Paginación estable y total:** `PageResponse` propio dentro de `data`, sin campos internos de Spring; todos los listados (los ~14 existentes) se paginan con orden y `size` máximo de 100.
- **Creación:** `201` con el recurso en `data` (se corrigen `POST /appeals`, `POST /admin/categories` y `POST /me/company-verification`, que pasa de `202` a `201` porque no hay procesamiento asíncrono).
- **Acciones de estado:** devuelven el DTO del recurso (oferta, cuenta, reporte, categoría) en lugar de `void`.
- **Acciones sin resultado:** `200` con `data: null` (`logout`, `resend-verification`, `verify-phone`, inicio y confirmación de recuperación). Se retira `MessageResponse`.
- **Tipos coherentes:** `targetId` numérico en todos los DTO; `status` de apelación como enum; `targetType` y `action` como enums donde el conjunto es cerrado. `actorId` sigue siendo texto porque puede ser `SYSTEM` o `SYSTEM_BOOTSTRAP`. Un solo DTO por recurso.
- **`GET /api/me`** incluye `id` y `roles`, para que el frontend no decodifique el token. No incluye la lista de permisos efectivos.
- **Registro:** `RegisterAccountResponse` deja de repetir `message`; el estado de la cuenta es un campo propio dentro de `data`.
- **Frontend:** el interceptor y `api-failure` leen `code`, `msg` y `details` del sobre; un helper único desenvuelve `data`; modelos y servicios (`PagedResult`, apelaciones, avisos, historial, categorías) se alinean con los DTO nuevos y las pantallas muestran copy propio en los éxitos.
- **Documentación:** `docs/api.md` documenta el sobre, la tabla de códigos de error y las formas de respuesta.
- **Pruebas de contrato:** una por forma (recurso, colección paginada, creación, acción de estado, acción sin resultado, error) que verifica estado de cabecera y los seis campos del cuerpo, y una prueba que falla si un controlador no devuelve `ApiResponse<T>`.

**Endpoints:** el change modifica la respuesta de **todos** los endpoints existentes y declara que cumplen el contrato de la API (errores y respuestas) definido en el contexto del proyecto, actualizado por este change.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `api-contract`: el spec nace en `standardize-api-errors` (ya archivado). Este change **modifica** los requisitos del error (cuerpo único, código estable, validación por campo, entradas inválidas, protocolo HTTP, fallos inesperados y errores de negocio) para que usen el sobre `ApiResponse<T>`, y **agrega** los requisitos del sobre de éxito, la paginación total, la creación con `201`, las acciones de estado y sin resultado, y la coherencia de tipos.

## Impact

- Backend: los 19 controladores y los DTO de todos los módulos, el manejo de errores en `common/error`, repositorios y servicios de los listados que pasan a paginarse, y sus pruebas (incluidas las 4 que hoy leen `$.code` o `$.details`).
- Frontend: `api-error.interceptor`, `api-failure`, `company-verification-page`, servicios y modelos de todos los módulos, y las pantallas que consumen listados, `me` o mensajes de éxito del servidor.
- Documentación: `docs/api.md` y el bloque de contrato de `openspec/config.yaml`, que se actualiza al implementar el change.
- **BREAKING** para cualquier cliente de la forma anterior (éxito y error); hoy solo lo consume el frontend de este repositorio, así que backend y frontend se despliegan juntos.
- Coordinación con `add-admin-moderation-history-ui` (que ya planea paginar `/admin/actions`: debe usar este cuerpo), `add-profile-search-ui` y `add-password-recovery-ui` (leen `code`, `msg` y `details` del sobre).

## Configuración para producción

No requiere variables nuevas. Se mantiene `spring.data.web.pageable.max-page-size=100`.

## Pendientes

- Paginación por cursor para colecciones muy grandes (change posterior).
- Revisar si `timestamp` y `path` en los éxitos justifican su costo cuando haya tráfico real.
