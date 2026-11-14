# moderation Specification

## Purpose

Proporciona herramientas y trazabilidad para revisar publicaciones y reportes, proteger a la comunidad y administrar las cuentas y categorías de la plataforma.

## Requirements

### Requirement: Revisión de publicaciones
El sistema SHALL permitir que moderadores revisen, aprueben, rechacen, oculten, restauren y cierren publicaciones, registrando el motivo y la decisión.

#### Scenario: Aprobación de publicación
- **WHEN** un moderador aprueba una publicación pendiente
- **THEN** el sistema registra quién y cuándo aprobó, y la hace visible si no existe otra restricción

#### Scenario: Rechazo con motivo
- **WHEN** un moderador rechaza una publicación
- **THEN** el sistema registra el motivo y lo comunica al autor

### Requirement: Revisión preventiva
El sistema SHALL someter a revisión previa las publicaciones nuevas y las publicaciones activas o inactivas que su autor edite, y SHALL marcar para revisión las publicaciones que alcancen el umbral de reportes.

#### Scenario: Publicación nueva
- **WHEN** un autor habilitado crea una publicación
- **THEN** el sistema la deja pendiente de revisión y no la muestra públicamente hasta que sea aprobada

#### Scenario: Publicación editada
- **WHEN** el autor edita una publicación activa o inactiva
- **THEN** el sistema la devuelve a revisión pendiente

#### Scenario: Publicación marcada
- **WHEN** una publicación cumple un criterio de revisión
- **THEN** el sistema la coloca en una cola de revisión sin afirmar que el contenido sea fraudulento

### Requirement: Reporte de publicaciones y usuarios
El sistema SHALL permitir que usuarios autenticados reporten publicaciones o usuarios mediante una categoría y, cuando corresponda, una explicación.

#### Scenario: Reporte recibido
- **WHEN** un usuario envía un reporte válido
- **THEN** el sistema registra reportante, objetivo, categoría, fecha y explicación suministrada

#### Scenario: Reporte duplicado
- **WHEN** un usuario intenta reportar repetidamente el mismo objetivo mientras su reporte previo sigue vigente
- **THEN** el sistema evita contar reportes duplicados de ese usuario como reportantes únicos

### Requirement: Gestión y trazabilidad de reportes
El sistema SHALL permitir a moderadores consultar, resolver o descartar reportes y conservar el historial de cada decisión.

#### Scenario: Reporte resuelto
- **WHEN** un moderador resuelve o descarta un reporte
- **THEN** el sistema registra responsable, fecha, resultado y motivo

### Requirement: Umbral de revisión de publicaciones
El sistema SHALL enviar una publicación a revisión al alcanzar diez reportes válidos de usuarios distintos.

#### Scenario: Se alcanza el umbral
- **WHEN** diez usuarios distintos reportan una publicación
- **THEN** el sistema la marca para revisión y la agrega a la cola de moderación

### Requirement: Suspensión de cuentas
El sistema SHALL permitir a moderadores suspender temporal o permanentemente cuentas, bloquear su acceso y registrar la razón y duración cuando aplique. Las cuentas con rol de administrador SHALL estar protegidas: solo otro administrador puede suspenderlas, nunca la última cuenta administradora activa, y la suspensión automática por reincidencia no les aplica.

#### Scenario: Cuenta suspendida
- **WHEN** un moderador suspende una cuenta
- **THEN** el sistema impide iniciar o renovar sesiones y conserva la acción en el historial de moderación

#### Scenario: Reincidencia reportada
- **WHEN** una cuenta sin rol de administrador, previamente suspendida temporalmente, acumula cinco nuevos reportes válidos
- **THEN** el sistema aplica suspensión permanente, registra la causa y permite al titular apelar

#### Scenario: Moderador intenta suspender a un administrador
- **WHEN** una cuenta sin rol de administrador intenta suspender una cuenta con rol de administrador
- **THEN** el sistema deniega la acción y no cambia el estado ni las sesiones de la cuenta

#### Scenario: Administrador suspende a otro administrador
- **WHEN** un administrador suspende a otro administrador y queda al menos un administrador activo distinto de la cuenta suspendida
- **THEN** el sistema aplica la suspensión como en cualquier otra cuenta

#### Scenario: Último administrador activo
- **WHEN** se intenta suspender a la única cuenta administradora activa
- **THEN** el sistema rechaza la acción con un conflicto y la cuenta sigue activa

#### Scenario: Suspensiones simultáneas entre administradores
- **WHEN** dos administradores, únicos activos, intentan suspenderse mutuamente al mismo tiempo
- **THEN** como máximo una de las suspensiones se aplica y siempre queda un administrador activo

#### Scenario: Reincidencia en una cuenta administradora
- **WHEN** una cuenta con rol de administrador cumple la condición de reincidencia
- **THEN** el sistema no la suspende automáticamente y conserva los reportes para revisión manual

### Requirement: Apelación
El sistema SHALL permitir a una persona solicitar revisión de una suspensión de cuenta o publicación y adjuntar una explicación o evidencia.

#### Scenario: Apelación presentada
- **WHEN** una persona presenta una apelación válida
- **THEN** el sistema registra la solicitud para revisión sin reactivar automáticamente la cuenta o publicación

### Requirement: Transparencia de moderación
El sistema SHALL informar al afectado el motivo de rechazo de una publicación o suspensión de una cuenta, sin revelar datos privados de reportantes.

#### Scenario: Notificación de acción
- **WHEN** una acción de moderación afecta una publicación o cuenta
- **THEN** el sistema comunica al afectado la acción y su motivo

### Requirement: Administración de categorías
El sistema SHALL permitir a administradores crear, editar y desactivar categorías, conservando las referencias históricas de publicaciones existentes.

#### Scenario: Categoría desactivada
- **WHEN** un administrador desactiva una categoría
- **THEN** la categoría deja de estar disponible para nuevas publicaciones y permanece asociada a publicaciones existentes

### Requirement: Acceso administrativo
El sistema SHALL restringir funciones de moderación y administración a cuentas con permisos administrativos apropiados.

#### Scenario: Usuario sin permiso administrativo
- **WHEN** un usuario sin permiso intenta ejecutar una acción de moderación
- **THEN** el sistema deniega la operación y no modifica el recurso

### Requirement: Contenido prohibido y seguridad comunitaria
El sistema SHALL permitir retirar contenido de estafas, esquemas piramidales, solicitudes de dinero para empleo, explotación sexual, actividades ilegales, suplantación, spam, datos personales de terceros o riesgo evidente.

#### Scenario: Contenido prohibido detectado
- **WHEN** un moderador determina que una publicación infringe las reglas de contenido
- **THEN** puede ocultarla o retirarla y registrar la razón
