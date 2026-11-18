# Spec Delta

## Purpose

Define el contrato uniforme de la API para que el frontend y cualquier cliente reconozcan la forma de toda respuesta sin adivinarla. Este change establece el contrato de errores: un cuerpo único, códigos estables y estados HTTP coherentes.

## ADDED Requirements

### Requirement: Cuerpo de error único
El sistema SHALL responder todo error, sin importar quién lo origine (controlador, validación, seguridad o fallo inesperado), con el cuerpo JSON `{ timestamp, status, error, code, message, path, details }` y `Content-Type` `application/json;charset=UTF-8`.

#### Scenario: Error de negocio
- **WHEN** una operación falla por una regla de negocio, por ejemplo registrar un teléfono ya registrado
- **THEN** la respuesta es 409 con `code` `PHONE_ALREADY_REGISTERED`, un `message` legible en español, el `path` solicitado y `details` vacío

#### Scenario: Marca de tiempo
- **WHEN** el sistema devuelve cualquier error
- **THEN** `timestamp` está en ISO-8601 UTC y `status` y `error` coinciden con el estado HTTP de la respuesta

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
- **THEN** ambas respuestas tienen el mismo `code` aunque el `message` pueda diferir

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
El sistema SHALL responder con 400 y `code` `VALIDATION_FAILED` cuando el cuerpo no cumple las reglas de validación, y SHALL listar en `details` un elemento `{ field, code, message }` por cada campo inválido.

#### Scenario: Campos obligatorios ausentes
- **WHEN** se envía `POST /api/auth/register` con `{}`
- **THEN** la respuesta es 400 con `code` `VALIDATION_FAILED` y `details` contiene un elemento por cada campo obligatorio ausente, con su `field` y un `code` propio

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
El sistema SHALL responder 500 con `code` `INTERNAL_ERROR` y un `message` genérico ante cualquier fallo inesperado, y SHALL NOT incluir en la respuesta trazas, nombres de clases, consultas ni texto de excepciones internas.

#### Scenario: Excepción no prevista
- **WHEN** un componente lanza una excepción no contemplada
- **THEN** la respuesta es 500 con `code` `INTERNAL_ERROR` y un mensaje genérico, y el detalle queda solo en el registro del servidor

#### Scenario: Mensaje de excepción interna
- **WHEN** la excepción inesperada contiene datos sensibles en su texto
- **THEN** ese texto no aparece en el `message` ni en `details`

### Requirement: Errores de negocio con estado y código declarados
El sistema SHALL emitir cada error de negocio con el estado HTTP y el `code` que le corresponden en el catálogo, y SHALL NOT incluir en el `message` texto de excepciones del framework.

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
