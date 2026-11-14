# Spec Delta

## MODIFIED Requirements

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
