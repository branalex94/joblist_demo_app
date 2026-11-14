# Spec Delta

## ADDED Requirements

### Requirement: Canal provisional de entrega de códigos
El sistema SHALL permitir configurar un canal provisional de entrega del código de verificación que lo registre en el log del servicio junto con el teléfono de destino, para que un operador lo entregue manualmente. Este canal MUST seleccionarse de forma explícita y SHALL excluir del log cualquier otra credencial.

#### Scenario: Código emitido con el canal provisional
- **WHEN** el sistema emite un código de verificación y el canal provisional está seleccionado
- **THEN** el log del servicio contiene una línea con un prefijo identificable, el teléfono de destino y el código, a un nivel visible en la configuración de producción

#### Scenario: El log no contiene otras credenciales
- **WHEN** el sistema registra la entrega de un código con el canal provisional
- **THEN** la línea no incluye contraseñas, tokens de sesión ni el hash almacenado del código

#### Scenario: Límites de emisión sin cambios
- **WHEN** se solicitan reenvíos con el canal provisional
- **THEN** se aplican los mismos límites de espera, ventana y vigencia que con cualquier otro canal

### Requirement: Canal de entrega obligatorio al iniciar
El sistema SHALL negarse a iniciar fuera del entorno local cuando no haya un canal de entrega de códigos seleccionado, e indicar en el mensaje de error cómo configurarlo. El sistema MUST NOT elegir el canal provisional por omisión fuera del entorno local.

#### Scenario: Inicio sin canal en un entorno no local
- **WHEN** el servicio inicia con un perfil distinto de `local` y sin canal de entrega seleccionado
- **THEN** el inicio falla con un mensaje que nombra la variable de configuración y los valores admitidos

#### Scenario: Inicio con el canal provisional en un entorno no local
- **WHEN** el servicio inicia con un perfil distinto de `local` y el canal provisional seleccionado de forma explícita
- **THEN** el servicio inicia y registra una advertencia indicando que los códigos se escriben en el log y no se entregan automáticamente al usuario

#### Scenario: Valor de canal no reconocido
- **WHEN** el servicio inicia con un valor de canal que no está soportado
- **THEN** el inicio falla con un mensaje que lista los valores admitidos

#### Scenario: Entorno local
- **WHEN** el servicio inicia con el perfil `local` sin seleccionar canal
- **THEN** el servicio usa el canal provisional, sin requerir configuración adicional
