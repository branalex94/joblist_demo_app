# Spec Delta

## ADDED Requirements

### Requirement: Recuperación de contraseña por código
El sistema SHALL permitir fijar una nueva contraseña a quien demuestre posesión de su teléfono con un código de un solo uso de 6 dígitos, SHALL responder a la solicitud de código sin revelar si la cuenta existe, y SHALL cerrar todas las sesiones de la cuenta al confirmar el cambio. Este requisito rige también el primer ingreso de una cuenta administrativa creada con contraseña inutilizable.

#### Scenario: Solicitud de código
- **WHEN** un cliente envía `POST /api/auth/recovery` con un teléfono de formato válido, exista o no una cuenta con ese teléfono, o se haya alcanzado el límite de envíos
- **THEN** el sistema responde `200` con el sobre `ApiResponse` completo (`data` nulo, `code` `OK`, `msg`, `details` vacío, `timestamp` y `path`) y el cuerpo es el mismo en todos esos casos

#### Scenario: Solicitud con teléfono de formato inválido
- **WHEN** un cliente envía `POST /api/auth/recovery` con un teléfono que no cumple el formato
- **THEN** el sistema responde `400` con el sobre de error, `code` `VALIDATION_FAILED`, `data` nulo y `details` con `{ field, code, msg }` para `phone`

#### Scenario: Confirmación válida
- **WHEN** un cliente envía `POST /api/auth/recovery/confirm` con el teléfono, el código vigente y una nueva contraseña de 12 a 72 caracteres
- **THEN** el sistema responde `200` con el sobre `ApiResponse` completo y `data` nulo, guarda la nueva contraseña, deja de aceptar el código y revoca todas las sesiones de la cuenta

#### Scenario: Código inválido, vencido o agotado
- **WHEN** el código no coincide, venció, se superaron los 5 intentos o no existe una cuenta con ese teléfono
- **THEN** el sistema responde `400` con el sobre de error, `code` `VERIFICATION_CODE_INVALID` y `data` nulo, sin distinguir entre esos casos

#### Scenario: Confirmación con datos de formato inválido
- **WHEN** el teléfono, el código (no son 6 dígitos) o la nueva contraseña (fuera de 12 a 72 caracteres) no cumplen el formato
- **THEN** el sistema responde `400` con el sobre de error, `code` `VALIDATION_FAILED`, `data` nulo y `details` con `{ field, code, msg }` por cada campo inválido

#### Scenario: Primer ingreso de un administrador
- **WHEN** una cuenta administrativa creada con contraseña inutilizable completa la recuperación con el código que le entregó el operador
- **THEN** la cuenta queda con la contraseña elegida y puede iniciar sesión con ella

### Requirement: Solicitud de recuperación en la interfaz
La interfaz SHALL ofrecer en el inicio de sesión el acceso "¿Olvidaste tu contraseña?" a una pantalla pública de solicitud (`/recovery`) que reciba el teléfono, valide su formato antes de enviarlo y muestre siempre el mismo mensaje genérico, sin afirmar que un código fue enviado ni distinguir entre cuentas existentes y no existentes. La pantalla SHALL estar disponible solo para visitantes sin sesión.

#### Scenario: Acceso desde el inicio de sesión
- **WHEN** una persona sin sesión abre el inicio de sesión
- **THEN** ve el enlace "¿Olvidaste tu contraseña?" que lleva a `/recovery`

#### Scenario: Solicitud enviada
- **WHEN** la persona envía un teléfono de formato válido y la solicitud responde `200`
- **THEN** la interfaz muestra el mensaje genérico, ofrece continuar a la confirmación con el teléfono ya cargado y no revela si la cuenta existe

#### Scenario: Teléfono inválido
- **WHEN** la persona intenta enviar un teléfono que no cumple el formato
- **THEN** la interfaz marca el campo, no llama al servicio y no cambia de pantalla

#### Scenario: Solicitud en curso o con error
- **WHEN** la solicitud está en curso o falla
- **THEN** la interfaz deshabilita el campo y la acción con un estado de carga contextual mientras dura, y ante un error muestra el mensaje del servicio sin bloquear la pantalla

#### Scenario: Ya tengo un código
- **WHEN** la persona elige "Ya tengo un código" en la solicitud
- **THEN** la interfaz lleva a `/recovery/confirm` sin enviar ninguna solicitud

#### Scenario: Visitante con sesión
- **WHEN** una persona con sesión abre `/recovery` o `/recovery/confirm`
- **THEN** la interfaz la redirige a la lista pública de ofertas (`/offers`), igual que con el inicio de sesión y el registro

### Requirement: Confirmación de recuperación en la interfaz
La interfaz SHALL ofrecer una pantalla pública de confirmación (`/recovery/confirm`) con teléfono, código de 6 dígitos, nueva contraseña de 12 a 72 caracteres y su confirmación, que SHALL poder abrirse directamente sin haber pasado por la solicitud. El teléfono SHALL ser siempre editable, SHALL cargarse al venir de la solicitud y NO SHALL viajar en la URL.

#### Scenario: Llegada desde la solicitud
- **WHEN** la persona continúa desde la solicitud
- **THEN** la confirmación muestra el teléfono ya cargado y editable

#### Scenario: Entrada directa con el código en la mano
- **WHEN** la persona abre `/recovery/confirm` directamente, por ejemplo después de que un operador le entregó el código
- **THEN** la confirmación muestra el teléfono vacío y editable, y permite completar el cambio sin solicitar otro código

#### Scenario: Validaciones antes de enviar
- **WHEN** el teléfono no cumple el formato, el código no son 6 dígitos, la contraseña no tiene de 12 a 72 caracteres o la confirmación no coincide
- **THEN** la interfaz marca cada campo inválido y no llama al servicio

#### Scenario: Confirmación exitosa
- **WHEN** la confirmación responde `200`
- **THEN** la interfaz lleva al inicio de sesión con un mensaje de éxito que indica que la contraseña cambió y que se cerraron las sesiones en todos los dispositivos

#### Scenario: Código inválido o vencido
- **WHEN** la confirmación responde `400` con `VERIFICATION_CODE_INVALID`
- **THEN** la interfaz muestra que el código es inválido o venció, conserva el teléfono y la nueva contraseña escritos, y ofrece pedir otro código

#### Scenario: Reenvío con espera
- **WHEN** la persona pide otro código desde la confirmación
- **THEN** la interfaz envía la solicitud de recuperación con el teléfono del formulario, muestra el mismo mensaje genérico y deshabilita el reenvío durante 60 segundos con una cuenta regresiva visible

#### Scenario: Operación en curso o error
- **WHEN** una operación de la confirmación está en curso o falla
- **THEN** la interfaz deshabilita los campos y acciones afectados con un estado de carga contextual, y ante un error muestra su mensaje sin bloquear la pantalla

### Requirement: Mensaje de éxito en el inicio de sesión
El inicio de sesión SHALL mostrar el mensaje de éxito de la recuperación cuando se llegó desde ella, y SHALL NOT mostrarlo en ninguna otra visita.

#### Scenario: Llegada desde una recuperación exitosa
- **WHEN** la persona llega al inicio de sesión desde una confirmación exitosa
- **THEN** la interfaz muestra el mensaje de éxito sobre el formulario con `role="status"`

#### Scenario: Visita normal
- **WHEN** la persona abre el inicio de sesión por cualquier otro camino
- **THEN** la interfaz no muestra ese mensaje

### Requirement: Destino por defecto de la interfaz
La interfaz SHALL usar la lista pública de ofertas laborales (`/offers`) como destino por defecto: tras un inicio de sesión sin ruta de origen, y cuando redirige a una persona fuera de una pantalla que no puede usar. La ruta raíz NO SHALL ser un destino por defecto mientras no sea un landing real.

#### Scenario: Inicio de sesión sin ruta de origen
- **WHEN** la persona inicia sesión sin haber sido enviada desde una ruta protegida
- **THEN** la interfaz la lleva a `/offers`

#### Scenario: Inicio de sesión con ruta de origen
- **WHEN** la persona fue enviada al inicio de sesión desde una ruta protegida
- **THEN** la interfaz la devuelve a esa ruta tras iniciar sesión

#### Scenario: Persona sin permiso de administración
- **WHEN** una persona sin rol administrativo, o cuya sesión no puede verificarse, abre una ruta de administración
- **THEN** la interfaz la redirige a `/offers`

#### Scenario: Ruta inexistente
- **WHEN** una persona abre una ruta que no existe
- **THEN** la interfaz la redirige a `/offers`
