# api-contract Specification

## Purpose

Define el contrato uniforme de la API para que el frontend y cualquier cliente reconozcan la forma de toda respuesta sin adivinarla. Este change establece el contrato de errores: un cuerpo único, códigos estables y estados HTTP coherentes.

## Requirements

### Requirement: Cuerpo de error único
El sistema SHALL responder todo error, sin importar quién lo origine (controlador, validación, seguridad o fallo inesperado), con el sobre de respuesta único: `data` igual a `null`, `code` del catálogo, `msg` legible, `details`, `timestamp` y `path`, y `Content-Type` `application/json;charset=UTF-8`.

#### Scenario: Error de negocio
- **WHEN** una operación falla por una regla de negocio, por ejemplo registrar un teléfono ya registrado
- **THEN** la respuesta es 409 con `data` `null`, `code` `PHONE_ALREADY_REGISTERED`, un `msg` legible en español, el `path` solicitado y `details` vacío

#### Scenario: Marca de tiempo
- **WHEN** el sistema devuelve cualquier error
- **THEN** `timestamp` está en ISO-8601 UTC y el estado HTTP de la cabecera es el único que indica el resultado

#### Scenario: Error de la capa de seguridad
- **WHEN** una petición sin token llega a una ruta protegida
- **THEN** la respuesta es 401 con `code` `UNAUTHENTICATED` y exactamente la misma forma de cuerpo que un error de negocio

#### Scenario: Acceso denegado
- **WHEN** una cuenta autenticada sin el rol requerido invoca una ruta protegida
- **THEN** la respuesta es 403 con `code` `ACCESS_DENIED` y la misma forma de cuerpo

### Requirement: Código de error estable
El sistema SHALL identificar cada error con un `code` en MAYÚSCULAS_CON_GUION_BAJO tomado de un catálogo único, y SHALL NOT cambiar el `code` de un error existente ni reutilizarlo para otro significado.

#### Scenario: Mismo código para el mismo error
- **WHEN** dos peticiones distintas provocan el mismo error de negocio
- **THEN** ambas respuestas tienen el mismo `code` aunque el `msg` pueda diferir

#### Scenario: Catálogo documentado
- **WHEN** se consulta `docs/api.md`
- **THEN** cada `code` que la API puede emitir aparece con su estado HTTP y su significado

#### Scenario: Estado y código de un conflicto
- **WHEN** un usuario se postula dos veces a la misma oferta
- **THEN** la respuesta es 409 con `code` `ALREADY_APPLIED`

#### Scenario: Recurso inexistente
- **WHEN** se solicita una oferta que no existe
- **THEN** la respuesta es 404 con `code` `OFFER_NOT_FOUND`

#### Scenario: Límite de uso
- **WHEN** se supera el límite de reenvíos del código de verificación
- **THEN** la respuesta es 429 con `code` `VERIFICATION_RESEND_LIMIT`

### Requirement: Errores de validación por campo
El sistema SHALL responder con 400 y `code` `VALIDATION_FAILED` cuando el cuerpo no cumple las reglas de validación, y SHALL listar en `details` un elemento `{ field, code, msg }` por cada campo inválido.

#### Scenario: Campos obligatorios ausentes
- **WHEN** se envía `POST /api/auth/register` con `{}`
- **THEN** la respuesta es 400 con `data` `null`, `code` `VALIDATION_FAILED` y `details` con un elemento por cada campo obligatorio ausente, con su `field`, un `code` propio y su `msg`

#### Scenario: Errores que no son de validación
- **WHEN** ocurre un error que no es de validación, por ejemplo un 404
- **THEN** `details` es una lista vacía y no se omite

### Requirement: Entradas inválidas son 400
El sistema SHALL responder 400 y nunca 500 cuando la entrada de la petición es inválida: cuerpo ilegible o malformado, tipo de parámetro o de ruta inválido, parámetro obligatorio ausente, orden desconocido o paginación inválida.

#### Scenario: JSON malformado
- **WHEN** se envía un cuerpo que no es JSON válido
- **THEN** la respuesta es 400 con `code` `MALFORMED_REQUEST`

#### Scenario: Tipo inválido en la ruta
- **WHEN** se invoca `GET /api/offers/abc` donde se espera un identificador numérico
- **THEN** la respuesta es 400 con `code` `INVALID_PARAMETER` y `details` indica el parámetro afectado

#### Scenario: Parámetro obligatorio ausente
- **WHEN** falta un parámetro de consulta obligatorio
- **THEN** la respuesta es 400 con `code` `INVALID_PARAMETER` y `details` indica el parámetro ausente

#### Scenario: Orden desconocido
- **WHEN** se invoca `GET /api/offers?sort=zzz`
- **THEN** la respuesta es 400 con `code` `INVALID_PARAMETER`, no 500

#### Scenario: Paginación inválida
- **WHEN** se invoca un listado con `page=-1`, `size=0` o `size=abc`
- **THEN** la respuesta es 400 con `code` `INVALID_PARAMETER`

#### Scenario: Tamaño de página sobre el máximo
- **WHEN** se invoca un listado con `size` mayor a 100
- **THEN** la respuesta es 200 con la página limitada a 100 elementos

### Requirement: Errores del protocolo HTTP
El sistema SHALL responder con el cuerpo de error único cuando la petición es válida como JSON pero el protocolo no la admite: ruta inexistente, método no soportado o `Content-Type` no soportado.

#### Scenario: Ruta inexistente
- **WHEN** se invoca una ruta que no existe
- **THEN** la respuesta es 404 con `code` `RESOURCE_NOT_FOUND`

#### Scenario: Método no soportado
- **WHEN** se invoca una ruta existente con un método que no admite
- **THEN** la respuesta es 405 con `code` `METHOD_NOT_ALLOWED`

#### Scenario: Content-Type no soportado
- **WHEN** se envía un cuerpo con un `Content-Type` que el endpoint no acepta
- **THEN** la respuesta es 415 con `code` `UNSUPPORTED_MEDIA_TYPE`

### Requirement: Fallos inesperados sin detalles internos
El sistema SHALL responder 500 con `code` `INTERNAL_ERROR` y un `msg` genérico ante cualquier fallo inesperado, y SHALL NOT incluir en la respuesta trazas, nombres de clases, consultas ni texto de excepciones internas.

#### Scenario: Excepción no prevista
- **WHEN** un componente lanza una excepción no contemplada
- **THEN** la respuesta es 500 con `data` `null`, `code` `INTERNAL_ERROR` y un mensaje genérico, y el detalle queda solo en el registro del servidor

#### Scenario: Mensaje de excepción interna
- **WHEN** la excepción inesperada contiene datos sensibles en su texto
- **THEN** ese texto no aparece en el `msg` ni en `details`

### Requirement: Errores de negocio con estado y código declarados
El sistema SHALL emitir cada error de negocio con el estado HTTP y el `code` que le corresponden en el catálogo, y SHALL NOT incluir en el `msg` texto de excepciones del framework.

#### Scenario: Credenciales inválidas
- **WHEN** una persona inicia sesión con teléfono o contraseña incorrectos
- **THEN** la respuesta es 401 con `code` `INVALID_CREDENTIALS` y un mensaje que no revela cuál de los dos datos falló

#### Scenario: Código de verificación inválido o vencido
- **WHEN** se confirma un código inválido o vencido
- **THEN** la respuesta es 400 con `code` `VERIFICATION_CODE_INVALID`

#### Scenario: Refresh token inválido
- **WHEN** se presenta un refresh token revocado, vencido o desconocido
- **THEN** la respuesta es 401 con `code` `INVALID_REFRESH_TOKEN`

#### Scenario: Transiciones de estado inválidas
- **WHEN** se intenta una acción que el estado actual del recurso no permite, por ejemplo revisar una solicitud que ya no está pendiente
- **THEN** la respuesta es 409 con el `code` del catálogo para ese conflicto

### Requirement: Sobre de respuesta único
El sistema SHALL responder todo endpoint, de éxito o de error, con el sobre JSON `ApiResponse` de seis campos siempre presentes: `data`, `code`, `msg`, `details`, `timestamp` y `path`. El estado HTTP SHALL viajar solo en la cabecera y el cuerpo SHALL NOT incluir `status`, `statusCode` ni `error`. El `Content-Type` SHALL ser `application/json;charset=UTF-8` en éxitos y errores.

#### Scenario: Consulta exitosa de un recurso
- **WHEN** se invoca `GET /api/offers/7` y la oferta existe
- **THEN** la respuesta es 200 con `data` igual al objeto de la oferta, `code` `OK`, un `msg` descriptivo, `details` vacío, `timestamp` en ISO-8601 UTC y `path` `/api/offers/7`

#### Scenario: Campos siempre presentes
- **WHEN** cualquier endpoint responde, con o sin recurso
- **THEN** el cuerpo contiene exactamente los seis campos; un `data` ausente se serializa como `null` y no se omite

#### Scenario: El estado vive solo en la cabecera
- **WHEN** cualquier endpoint responde
- **THEN** el cuerpo no contiene `status`, `statusCode` ni `error`, y el estado HTTP de la cabecera es el único que indica el resultado

#### Scenario: Mismo tipo de contenido
- **WHEN** cualquier endpoint responde, con éxito o con error
- **THEN** el `Content-Type` es `application/json;charset=UTF-8`

#### Scenario: Endpoint de salud
- **WHEN** se invoca `GET /api/public/health`
- **THEN** la respuesta es 200 con el sobre y `data` igual a `{ "status": "ok" }`

#### Scenario: Controlador con otra forma de respuesta
- **WHEN** se agrega o modifica un endpoint cuya firma no devuelve el sobre
- **THEN** la verificación automática del contrato falla y el cambio no pasa las pruebas

### Requirement: Código y mensaje de éxito
El sistema SHALL responder todo éxito (2xx) con `code` igual a `OK`, `details` vacío y un `msg` descriptivo no vacío, y SHALL NOT definir códigos de éxito distintos por acción.

#### Scenario: Código de éxito uniforme
- **WHEN** cualquier endpoint responde 200 o 201
- **THEN** `code` es `OK` y `details` es una lista vacía

#### Scenario: Mensaje descriptivo
- **WHEN** cualquier endpoint responde con éxito
- **THEN** `msg` es un texto no vacío y la interfaz no depende de su contenido para decidir su comportamiento

### Requirement: Colecciones siempre paginadas
El sistema SHALL devolver toda colección, sin excepción, como `data` igual a `{ content, page: { size, number, totalElements, totalPages } }`, y SHALL NOT devolver arreglos sueltos ni campos internos de Spring (`pageable`, `sort`, `empty`, `first`, `last`).

#### Scenario: Listado público
- **WHEN** se invoca `GET /api/offers?page=0&size=12`
- **THEN** la respuesta es 200 con `data.content` de hasta 12 elementos y `data.page` con `size`, `number`, `totalElements` y `totalPages`

#### Scenario: Listado administrativo
- **WHEN** un administrador invoca `GET /api/admin/actions`
- **THEN** la respuesta es 200 con `data` paginado, de 20 elementos por defecto, no el historial completo

#### Scenario: Catálogo de categorías
- **WHEN** se invoca `GET /api/categories?size=100`
- **THEN** la respuesta es 200 con `data` paginado que contiene todas las categorías activas mientras sean 100 o menos

#### Scenario: Colección vacía
- **WHEN** una colección no tiene elementos
- **THEN** la respuesta es 200 con `data.content` igual a `[]` y `data.page.totalElements` igual a 0, no 404

#### Scenario: Página fuera de rango
- **WHEN** se invoca un listado con un `page` mayor a la última página
- **THEN** la respuesta es 200 con `data.content` vacío y `data.page.totalElements` con el total real

#### Scenario: Sin campos internos de Spring
- **WHEN** se invoca cualquier listado
- **THEN** `data` contiene solo `content` y `page`, y `data.page` contiene solo `size`, `number`, `totalElements` y `totalPages`

#### Scenario: Orden estable entre páginas
- **WHEN** se recorren las páginas de un listado sin `sort`
- **THEN** cada elemento aparece una sola vez porque el orden por defecto es determinista

### Requirement: Creación responde 201 con el recurso
El sistema SHALL responder con 201 y el recurso creado en `data` todo `POST` que cree un recurso.

#### Scenario: Crear una oferta
- **WHEN** un publicador autorizado invoca `POST /api/offers` con datos válidos
- **THEN** la respuesta es 201 con `data` igual a la oferta creada y `code` `OK`

#### Scenario: Crear una apelación
- **WHEN** una cuenta invoca `POST /api/appeals` con datos válidos
- **THEN** la respuesta es 201 con `data` igual a la apelación creada, no 200

#### Scenario: Crear una categoría
- **WHEN** un administrador invoca `POST /api/admin/categories` con un nombre válido
- **THEN** la respuesta es 201 con `data` igual a la categoría creada

#### Scenario: Solicitar la verificación de empresa
- **WHEN** una cuenta invoca `POST /api/me/company-verification` con datos válidos
- **THEN** la respuesta es 201 con `data` igual a la solicitud creada, no 202

#### Scenario: Registro de cuenta
- **WHEN** se invoca `POST /api/auth/register` con datos válidos
- **THEN** la respuesta es 201 con `data` igual a `{ "status": ... }`, sin repetir un mensaje dentro de `data`

#### Scenario: Errores al crear
- **WHEN** la creación falla por validación o por un conflicto
- **THEN** la respuesta usa el sobre de error con el estado y el `code` del catálogo, por ejemplo 400 `VALIDATION_FAILED` o 409 `ALREADY_APPLIED`

### Requirement: Acciones de estado devuelven el recurso actualizado
El sistema SHALL responder con 200 y, en `data`, el mismo objeto que devuelve el `GET` del recurso, toda acción que cambie el estado de un recurso existente, y SHALL NOT dejar esas acciones sin cuerpo.

#### Scenario: Moderar una oferta
- **WHEN** un moderador invoca `PATCH /api/admin/offers/{id}/moderation` con una acción válida
- **THEN** la respuesta es 200 con `data` igual a la oferta con su estado actualizado

#### Scenario: Revisar una oferta pendiente
- **WHEN** un moderador invoca `PATCH /api/admin/offers/{id}/review` con una decisión válida
- **THEN** la respuesta es 200 con `data` igual a la oferta con su estado actualizado

#### Scenario: Suspender o restaurar una cuenta
- **WHEN** un administrador invoca `PATCH /api/admin/accounts/{id}/suspension` o `/restore`
- **THEN** la respuesta es 200 con `data` igual a la cuenta con su estado actualizado

#### Scenario: Resolver un reporte
- **WHEN** un moderador invoca `PATCH /api/admin/reports/{id}/resolution`
- **THEN** la respuesta es 200 con `data` igual al reporte con su estado actualizado

#### Scenario: Desactivar una categoría
- **WHEN** un administrador invoca `PATCH /api/admin/categories/{id}/deactivate`
- **THEN** la respuesta es 200 con `data` igual a la categoría con `active` falso

#### Scenario: Acción sobre un recurso inexistente
- **WHEN** una acción de estado apunta a un recurso que no existe
- **THEN** la respuesta es 404 con el sobre de error y el `code` del catálogo para ese recurso, por ejemplo `OFFER_NOT_FOUND`

### Requirement: Acciones sin resultado responden 200 con data nulo
El sistema SHALL responder con 200 y `data` igual a `null` toda acción que no afecte a un recurso direccionable, y SHALL NOT usar 204, cuerpos vacíos ni un objeto de mensaje.

#### Scenario: Cerrar sesión
- **WHEN** se invoca `POST /api/auth/logout` con un refresh token válido
- **THEN** la respuesta es 200 con `data` `null` y `code` `OK`

#### Scenario: Acciones de verificación y recuperación
- **WHEN** se invoca `POST /api/auth/verify-phone`, `/resend-verification`, `/recovery` o `/recovery/confirm` con datos válidos
- **THEN** la respuesta es 200 con `data` `null` y `code` `OK`

#### Scenario: Error en una acción sin resultado
- **WHEN** una acción sin resultado falla, por ejemplo un código de verificación vencido
- **THEN** la respuesta es 400 con `data` `null` y `code` `VERIFICATION_CODE_INVALID`

### Requirement: Acciones que emiten un resultado
El sistema SHALL responder con 200 y el resultado en `data` toda acción que emita un resultado sin crear un recurso direccionable.

#### Scenario: Iniciar sesión
- **WHEN** se invoca `POST /api/auth/login` con credenciales válidas
- **THEN** la respuesta es 200 con `data` igual al par de tokens y `code` `OK`

#### Scenario: Renovar sesión
- **WHEN** se invoca `POST /api/auth/refresh` con un refresh token válido
- **THEN** la respuesta es 200 con `data` igual al nuevo par de tokens

### Requirement: Tipos coherentes entre recursos
El sistema SHALL representar un mismo concepto con el mismo tipo en todos los recursos: identificadores numéricos, conjuntos cerrados como enumeraciones en texto y fechas en ISO-8601, con un único objeto por recurso.

#### Scenario: Identificador del objetivo
- **WHEN** se consulta un reporte, una apelación, un aviso o el historial de moderación
- **THEN** `targetId` es un número en todos ellos

#### Scenario: Estado de apelación
- **WHEN** se consulta una apelación
- **THEN** `status` es uno de los valores del enum de estados de apelación, en texto

#### Scenario: Actor del historial
- **WHEN** una acción de moderación la ejecutó el sistema
- **THEN** `actorId` es texto, por ejemplo `SYSTEM` o `SYSTEM_BOOTSTRAP`, y el resto de los identificadores sigue siendo numérico

#### Scenario: Mismo objeto al crear y al consultar
- **WHEN** se crea un recurso y luego se consulta con su `GET`
- **THEN** `data` de la creación tiene los mismos campos que `data` de la consulta

### Requirement: La cuenta autenticada se identifica en su consulta
El sistema SHALL incluir `id` y `roles` en la respuesta de `GET /api/me`, de modo que el cliente no necesite decodificar el token.

#### Scenario: Consultar la cuenta propia
- **WHEN** una cuenta autenticada invoca `GET /api/me`
- **THEN** la respuesta es 200 con `data` que incluye `id` numérico, `roles` como lista de textos y los demás campos de la cuenta

#### Scenario: Consultar sin sesión
- **WHEN** se invoca `GET /api/me` sin token
- **THEN** la respuesta es 401 con el sobre de error y `code` `UNAUTHENTICATED`
