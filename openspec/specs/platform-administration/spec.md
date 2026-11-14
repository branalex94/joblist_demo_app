# platform-administration Specification

## Purpose

Define cómo se crea, promueve, recupera y bloquea el acceso administrativo de la plataforma mediante un procedimiento operativo controlado, sin endpoints públicos ni manejo de contraseñas.

## Requirements

### Requirement: Alta del administrador inicial
El procedimiento operativo SHALL crear, a partir de un teléfono y un nombre, una cuenta activa con teléfono verificado y rol de administrador cuya contraseña no permite iniciar sesión. El procedimiento MUST NOT recibir ni almacenar contraseñas.

#### Scenario: Cuenta nueva
- **WHEN** el operador ejecuta el alta para un teléfono sin cuenta
- **THEN** existe una cuenta activa, con teléfono verificado, con los roles de usuario y administrador y sin contraseña utilizable

#### Scenario: Cuenta sin contraseña utilizable
- **WHEN** alguien intenta iniciar sesión en la cuenta recién creada con cualquier contraseña
- **THEN** el sistema responde con credenciales inválidas, sin error del servidor

#### Scenario: Primer ingreso por recuperación
- **WHEN** la persona solicita la recuperación de contraseña de su cuenta y la confirma con el código que el operador le entrega
- **THEN** la persona fija su contraseña e inicia sesión con rol de administrador

#### Scenario: Teléfono ya registrado sin rol de administrador
- **WHEN** el alta se ejecuta para un teléfono que ya tiene una cuenta sin rol de administrador
- **THEN** el procedimiento se rechaza, indica que debe usarse la promoción y no modifica la cuenta

#### Scenario: Alta repetida
- **WHEN** el alta se ejecuta para un teléfono que ya pertenece a un administrador
- **THEN** el procedimiento termina sin duplicar ni modificar la cuenta

### Requirement: Promoción de una cuenta existente
El procedimiento operativo SHALL agregar el rol de administrador a una cuenta existente sin modificar su contraseña, su estado ni sus sesiones.

#### Scenario: Cuenta promovida
- **WHEN** el operador promueve una cuenta existente
- **THEN** la cuenta conserva sus roles anteriores, suma el de administrador y mantiene su contraseña, estado y sesiones

#### Scenario: Cuenta inexistente
- **WHEN** el operador promueve un teléfono sin cuenta
- **THEN** el procedimiento se rechaza sin crear nada

#### Scenario: Sesión abierta al momento de la promoción
- **WHEN** la persona promovida tenía una sesión abierta
- **THEN** obtiene los permisos de administrador al renovar su sesión o al iniciar sesión de nuevo

### Requirement: Recuperación del acceso administrativo
El procedimiento operativo SHALL garantizar el rol de administrador de una cuenta, reactivarla, invalidar su contraseña actual y revocar todas sus sesiones, de modo que solo recupere el acceso mediante el flujo de recuperación de contraseña.

#### Scenario: Administrador sin acceso
- **WHEN** el operador ejecuta la recuperación sobre la cuenta de un administrador suspendido o que perdió su contraseña
- **THEN** la cuenta queda activa, su contraseña anterior deja de funcionar y sus sesiones quedan revocadas

#### Scenario: Acceso restablecido
- **WHEN** la persona confirma la recuperación de contraseña con el código que el operador le entrega
- **THEN** inicia sesión con la contraseña nueva y con rol de administrador

#### Scenario: Cuenta bloqueada
- **WHEN** el operador ejecuta la recuperación sobre una cuenta que fue bloqueada
- **THEN** la cuenta vuelve a estar activa con rol de administrador y sin contraseña utilizable

#### Scenario: Cuenta inexistente
- **WHEN** el operador ejecuta la recuperación para un teléfono sin cuenta
- **THEN** el procedimiento se rechaza sin crear nada

### Requirement: Bloqueo de una cuenta administradora comprometida
El procedimiento operativo SHALL suspender una cuenta administradora, revocar sus sesiones y quitarle el rol de administrador sin depender de la cuenta afectada ni de otro administrador, incluso si es la única.

#### Scenario: Cuenta bloqueada
- **WHEN** el operador bloquea una cuenta administradora
- **THEN** la cuenta no puede iniciar ni renovar sesión, deja de tener el rol de administrador y conserva sus demás roles

#### Scenario: Único administrador
- **WHEN** el operador bloquea la única cuenta administradora activa
- **THEN** el bloqueo se aplica y el acceso administrativo se restablece con el alta o la recuperación de una cuenta

### Requirement: Operación segura y auditable
Cada operación del procedimiento SHALL ser repetible, SHALL validar sus parámetros antes de modificar datos, SHALL no cambiar nada hasta recibir una confirmación explícita y SHALL registrar en el historial de moderación una acción con actor del sistema.

#### Scenario: Sin confirmación
- **WHEN** el operador ejecuta una operación sin confirmación explícita
- **THEN** el procedimiento muestra el estado actual y el cambio previsto de la cuenta y no modifica ningún dato

#### Scenario: Parámetros inválidos
- **WHEN** el operador indica una operación desconocida, un teléfono con formato inválido o no indica el nombre en el alta
- **THEN** el procedimiento se rechaza con un mensaje que explica el error y no modifica ningún dato

#### Scenario: Operación aplicada
- **WHEN** se aplica una operación sobre una cuenta
- **THEN** el historial de moderación registra la operación, la cuenta afectada y la fecha con actor `SYSTEM_BOOTSTRAP`, y el procedimiento muestra el estado resultante de la cuenta

#### Scenario: Falla a mitad de la operación
- **WHEN** una operación falla antes de terminar
- **THEN** no queda ningún cambio parcial en la cuenta ni en el historial
