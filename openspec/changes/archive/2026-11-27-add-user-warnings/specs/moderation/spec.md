# Spec Delta

## ADDED Requirements

### Requirement: Advertir a una cuenta
El sistema SHALL permitir a un moderador o administrador advertir a una cuenta mediante `POST /admin/accounts/{id}/warnings` con un motivo obligatorio de hasta 1000 caracteres. Advertir NO SHALL cambiar el estado de la cuenta ni cerrar sus sesiones, y una cuenta puede recibir varias advertencias.

#### Scenario: Advertir a una cuenta
- **WHEN** un moderador envía `POST /admin/accounts/{id}/warnings` con un motivo sobre una cuenta existente
- **THEN** responde 201 con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío, `timestamp` y `path`) y `data` con la acción registrada: `id`, `actorId` del moderador, `targetType` `USER`, `targetId` de la cuenta, `action` `WARN`, el motivo en `reason` y `createdAt`

#### Scenario: La cuenta sigue igual
- **WHEN** se advierte a una cuenta activa
- **THEN** la cuenta conserva su estado y sus roles, y su sesión sigue vigente

#### Scenario: Varias advertencias
- **WHEN** se advierte dos veces a la misma cuenta
- **THEN** cada `POST` responde 201 con su propia acción y la cuenta tiene dos advertencias

#### Scenario: Advertir a una cuenta suspendida
- **WHEN** se advierte a una cuenta que está suspendida
- **THEN** responde 201 con la acción registrada y la cuenta sigue suspendida

#### Scenario: Motivo ausente, en blanco o demasiado largo
- **WHEN** se envía `POST /admin/accounts/{id}/warnings` sin motivo, con el motivo en blanco o con más de 1000 caracteres
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field: reason, code, msg }`, y nada se registra

#### Scenario: Cuenta inexistente
- **WHEN** se envía `POST /admin/accounts/{id}/warnings` con un `id` que no existe
- **THEN** responde 404 con `code` `ACCOUNT_NOT_FOUND` y `data` null

#### Scenario: Identificador inválido
- **WHEN** se envía `POST /admin/accounts/abc/warnings`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Sin permiso
- **WHEN** una persona sin rol administrativo envía `POST /admin/accounts/{id}/warnings`
- **THEN** responde 403 con `code` `ACCESS_DENIED`, y sin sesión responde 401 con `code` `UNAUTHENTICATED`, ambos con `data` null

### Requirement: Registro y aviso de una advertencia
El sistema SHALL registrar cada advertencia en el historial de moderación y avisar a la cuenta advertida con un aviso `USER` / `WARN` que lleva el motivo, en una sola transacción: si algo falla no queda ni registro ni aviso.

#### Scenario: El historial registra la advertencia
- **WHEN** se advierte a una cuenta
- **THEN** `GET /admin/actions` muestra un registro `WARN` sobre esa cuenta (`USER`), con el moderador como actor, el motivo y la fecha

#### Scenario: La persona recibe un aviso
- **WHEN** se advierte a una cuenta
- **THEN** `GET /notifications/mine` de esa cuenta incluye un aviso con `targetType` `USER`, `action` `WARN` y el motivo, y cuenta como aviso sin leer

#### Scenario: La interfaz rotula el aviso
- **WHEN** la persona abre «Mis avisos» con un aviso `USER` / `WARN`
- **THEN** la lista lo rotula «Recibiste una advertencia de moderación», con su motivo

#### Scenario: Todo o nada
- **WHEN** advertir falla en cualquier paso
- **THEN** no queda registro en el historial ni aviso para la cuenta

### Requirement: Protección de administradores al advertir
El sistema SHALL permitir advertir a una cuenta con rol `ADMIN` solo a un administrador. El rol del actor se lee de la cuenta y no del token. Advertir NO SHALL aplicar la regla de la última cuenta administradora activa, que es propia de la suspensión.

#### Scenario: Un moderador no advierte a un administrador
- **WHEN** un moderador que no es administrador envía `POST /admin/accounts/{id}/warnings` sobre una cuenta `ADMIN`
- **THEN** responde 403 con `code` `ADMIN_WARNING_FORBIDDEN` y `data` null, y nada se registra

#### Scenario: Un administrador advierte a otro
- **WHEN** un administrador envía `POST /admin/accounts/{id}/warnings` sobre otra cuenta `ADMIN`, aunque sea la única administradora activa
- **THEN** responde 201 con la acción registrada

#### Scenario: Un moderador advierte a una cuenta que no es administradora
- **WHEN** un moderador envía `POST /admin/accounts/{id}/warnings` sobre una cuenta con rol `MODERATOR` o `EMPLOYER`
- **THEN** responde 201 con la acción registrada

### Requirement: Conteo de advertencias de una cuenta
El sistema SHALL informar `warningCount` en cada cuenta que devuelve la administración (`GET /admin/accounts` y las respuestas de suspender y restaurar), contado desde las acciones `WARN` del historial de esa cuenta y sin ninguna otra fuente.

#### Scenario: Cuenta sin advertencias
- **WHEN** una cuenta nunca fue advertida
- **THEN** su `warningCount` es 0

#### Scenario: Cuenta advertida
- **WHEN** una cuenta fue advertida tres veces
- **THEN** su `warningCount` es 3 en `GET /admin/accounts`, y no cambia con las advertencias de otras cuentas ni con otras acciones del historial

#### Scenario: El listado informa el conteo de cada cuenta
- **WHEN** un moderador envía `GET /admin/accounts`
- **THEN** responde 200 con el sobre completo y `data` con la página `{ content, page: { size, number, totalElements, totalPages } }`, cada cuenta con los mismos campos de siempre más su `warningCount`, ordenadas por `id` por defecto

#### Scenario: Suspender y restaurar informan el conteo
- **WHEN** se suspende o se restaura una cuenta advertida dos veces
- **THEN** la respuesta 200 incluye `warningCount` 2

#### Scenario: Paginación o permisos inválidos al listar
- **WHEN** se envía `GET /admin/accounts?sort=otro`, o lo envía una persona sin rol administrativo o sin sesión
- **THEN** responde 400 con `code` `INVALID_PARAMETER`, 403 con `code` `ACCESS_DENIED` o 401 con `code` `UNAUTHENTICATED`, con `data` null

### Requirement: Advertir desde la pantalla de cuentas
La pantalla de cuentas (`/admin/users`) SHALL mostrar el número de advertencias de cada cuenta y ofrecer «Advertir» en las cuentas que no están suspendidas, con el motivo que la página ya pide para suspender y restaurar.

#### Scenario: Mostrar las advertencias
- **WHEN** un moderador abre la pantalla de cuentas
- **THEN** cada cuenta muestra «Advertencias: N» con su `warningCount`

#### Scenario: Advertir con motivo
- **WHEN** la persona escribe un motivo y elige «Advertir» en una cuenta
- **THEN** la interfaz envía `POST /api/admin/accounts/{id}/warnings` con el motivo recortado, y al recibir 201 suma una advertencia al conteo de esa cuenta, limpia el motivo y confirma la acción

#### Scenario: Advertir sin motivo
- **WHEN** la persona elige «Advertir» con el motivo vacío o solo espacios
- **THEN** la interfaz no envía la solicitud y muestra bajo el campo del motivo «Escribe el motivo de la advertencia.»

#### Scenario: Cuenta suspendida
- **WHEN** una cuenta está suspendida
- **THEN** la interfaz ofrece «Restaurar» y no ofrece «Advertir» para ella

#### Scenario: Advertencia en curso
- **WHEN** hay una acción en curso sobre una cuenta
- **THEN** la interfaz deshabilita las acciones, apaga el indicador cuando termina, también si falla, y no envía una segunda solicitud

#### Scenario: Falla al advertir
- **WHEN** el servidor rechaza o falla al advertir
- **THEN** la interfaz muestra el mensaje de error junto a la acción, no cambia el conteo y permite reintentar
