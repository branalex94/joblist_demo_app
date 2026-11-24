# Spec Delta

## ADDED Requirements

### Requirement: Marcar un aviso como leído
El sistema SHALL permitir a la persona marcar como leído uno de sus avisos de moderación mediante `PATCH /notifications/{id}/read`, que fija su fecha de lectura y responde con el aviso. La operación SHALL ser idempotente: repetirla conserva la fecha de lectura original.

#### Scenario: Marcar un aviso nuevo
- **WHEN** una persona autenticada envía `PATCH /notifications/{id}/read` sobre un aviso propio sin leer
- **THEN** responde 200 con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío, `timestamp` y `path`) y `data` con el aviso, con `readAt` igual al instante de la operación

#### Scenario: Marcar un aviso ya leído
- **WHEN** la persona envía `PATCH /notifications/{id}/read` sobre un aviso propio que ya tiene `readAt`
- **THEN** responde 200 con el sobre completo y `data` con el aviso, y su `readAt` no cambia

#### Scenario: Aviso de otra persona o inexistente
- **WHEN** la persona envía `PATCH /notifications/{id}/read` con el id de un aviso de otra persona o que no existe
- **THEN** responde 404 con `code` `NOTICE_NOT_FOUND` y `data` null, y ningún aviso cambia

#### Scenario: Identificador inválido
- **WHEN** la persona envía `PATCH /notifications/abc/read`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Sin sesión
- **WHEN** una petición sin sesión válida envía `PATCH /notifications/{id}/read`
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

### Requirement: Marcar todos los avisos como leídos
El sistema SHALL permitir a la persona marcar como leídos todos sus avisos sin leer mediante `PATCH /notifications/mine/read`, sin afectar los de otras personas ni cambiar la fecha de los ya leídos.

#### Scenario: Marcar todos
- **WHEN** una persona con avisos sin leer envía `PATCH /notifications/mine/read`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` null, y todos sus avisos quedan con `readAt`

#### Scenario: Sin avisos sin leer
- **WHEN** una persona sin avisos sin leer envía `PATCH /notifications/mine/read`
- **THEN** responde 200 con el sobre completo y `data` null, y ningún aviso cambia

#### Scenario: Los avisos ajenos no cambian
- **WHEN** una persona envía `PATCH /notifications/mine/read` y otra persona tiene avisos sin leer
- **THEN** los avisos de la otra persona siguen sin `readAt`

#### Scenario: Sin sesión al marcar todos
- **WHEN** una petición sin sesión válida envía `PATCH /notifications/mine/read`
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

### Requirement: Conteo de avisos sin leer
El sistema SHALL informar cuántos avisos sin leer tiene la persona mediante `GET /notifications/mine/unread-count`, que cuenta solo los avisos propios sin fecha de lectura.

#### Scenario: Con avisos sin leer
- **WHEN** una persona con tres avisos, uno de ellos leído, envía `GET /notifications/mine/unread-count`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` `{ count: 2 }`

#### Scenario: Sin avisos
- **WHEN** una persona sin avisos envía `GET /notifications/mine/unread-count`
- **THEN** responde 200 con el sobre completo y `data` `{ count: 0 }`

#### Scenario: Sin sesión al contar
- **WHEN** una petición sin sesión válida envía `GET /notifications/mine/unread-count`
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

### Requirement: Pantalla Mis avisos
La interfaz SHALL ofrecer en `/notices` (solo con sesión) la lista paginada de los avisos de la persona, del más reciente al más antiguo, con un rótulo en español de lo ocurrido, el motivo, la fecha y su condición de nuevo o leído. Abrir un aviso sin leer SHALL marcarlo como leído.

#### Scenario: Lista con avisos
- **WHEN** una persona con avisos abre `/notices`
- **THEN** la pantalla lista sus avisos con el rótulo de lo ocurrido (por ejemplo «Tu oferta fue ocultada»), el motivo y la fecha, y distingue visualmente los nuevos de los leídos

#### Scenario: Sin avisos en la pantalla
- **WHEN** una persona sin avisos abre `/notices`
- **THEN** la pantalla muestra un estado vacío que lo indica

#### Scenario: Abrir un aviso nuevo
- **WHEN** la persona abre un aviso nuevo
- **THEN** la interfaz llama a `PATCH /notifications/{id}/read`, el aviso pasa a leído y el indicador de la cabecera baja en uno

#### Scenario: Marcar todos desde la pantalla
- **WHEN** la persona elige «Marcar todos como leídos»
- **THEN** la interfaz llama a `PATCH /notifications/mine/read`, todos los avisos pasan a leídos y el indicador de la cabecera desaparece; mientras la solicitud está en curso la acción queda deshabilitada y, si falla, vuelve a quedar disponible con el error junto al botón

#### Scenario: Aviso de una oferta
- **WHEN** un aviso tiene como objetivo una oferta
- **THEN** ofrece un enlace a `/my-offers`, donde la oferta muestra su estado y su motivo

#### Scenario: Acción sin rótulo conocido
- **WHEN** un aviso trae una acción para la que la interfaz no tiene rótulo, como las de apelación
- **THEN** la pantalla muestra el rótulo genérico «Aviso de moderación» con su motivo y no falla

#### Scenario: Error al cargar
- **WHEN** falla la carga de los avisos
- **THEN** la pantalla muestra el error con la opción de reintentar y no queda en estado de carga

#### Scenario: Sin sesión en la pantalla
- **WHEN** una persona sin sesión abre `/notices`
- **THEN** la interfaz la lleva al inicio de sesión
