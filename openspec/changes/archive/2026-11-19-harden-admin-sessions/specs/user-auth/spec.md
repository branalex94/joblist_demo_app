# Spec Delta

## MODIFIED Requirements

### Requirement: Inicio, renovación y cierre de sesión
El sistema SHALL autenticar credenciales válidas, emitir credenciales de sesión de duración limitada, permitir su renovación y revocarlas al cerrar sesión. La duración depende de los roles que la cuenta tenga al iniciar y al renovar la sesión: las cuentas privilegiadas (`ADMIN` o `MODERATOR`) siguen el requisito de sesión privilegiada; las demás conservan 1 hora para el token de acceso y 7 días para el de renovación.

#### Scenario: Inicio de sesión válido
- **WHEN** una cuenta activa presenta credenciales válidas en `POST /api/auth/login`
- **THEN** el sistema responde `200` con el sobre `ApiResponse` completo y, en `data`, el par de tokens, e inicia la sesión

#### Scenario: Cierre de sesión
- **WHEN** una persona autenticada cierra sesión
- **THEN** el sistema revoca la credencial renovable asociada y deja de aceptarla

#### Scenario: Renovación válida
- **WHEN** un cliente envía `POST /api/auth/refresh` con una credencial renovable vigente de una cuenta activa
- **THEN** el sistema responde `200` con el sobre `ApiResponse` completo y, en `data`, un par de tokens nuevo, y la credencial anterior deja de aceptarse

#### Scenario: Renovación rechazada
- **WHEN** un cliente envía `POST /api/auth/refresh` con una credencial renovable desconocida, revocada, vencida o de una cuenta que ya no está activa
- **THEN** el sistema responde `401` con el sobre de error, `code` `INVALID_REFRESH_TOKEN` y `data` nulo, sin distinguir entre esos casos

#### Scenario: Renovación con cuerpo inválido
- **WHEN** un cliente envía `POST /api/auth/refresh` sin `refreshToken` o con uno vacío o de más de 256 caracteres
- **THEN** el sistema responde `400` con el sobre de error, `code` `VALIDATION_FAILED`, `data` nulo y `details` con `{ field, code, msg }` para `refreshToken`

## ADDED Requirements

### Requirement: Sesión de cuentas privilegiadas
El sistema SHALL limitar la sesión de una cuenta con rol `ADMIN` o `MODERATOR` con tres valores configurables: una inactividad máxima (por defecto 15 minutos), una duración absoluta desde el inicio de sesión (por defecto 8 horas) y una vigencia corta del token de acceso (por defecto 5 minutos). Los tres valores SHALL ser los mismos para ambos roles.

#### Scenario: Token de acceso corto
- **WHEN** una cuenta privilegiada inicia sesión o renueva su sesión
- **THEN** el token de acceso emitido vence en 5 minutos y la credencial renovable vence a los 15 minutos de su emisión

#### Scenario: Sesión activa se mantiene
- **WHEN** una cuenta privilegiada renueva su sesión antes de cumplir 15 minutos sin renovarla y sin superar las 8 horas desde su inicio de sesión
- **THEN** el sistema emite un par de tokens nuevo y la credencial renovable nueva vence 15 minutos después de su emisión

#### Scenario: Inactividad máxima superada
- **WHEN** una cuenta privilegiada intenta renovar su sesión después de 15 minutos sin haberla renovado
- **THEN** el sistema responde `401` con el sobre de error, `code` `INVALID_REFRESH_TOKEN` y `data` nulo, sin emitir tokens

#### Scenario: Tope absoluto superado
- **WHEN** una cuenta privilegiada con actividad continua intenta renovar su sesión cuando pasaron 8 horas desde su inicio de sesión
- **THEN** el sistema responde `401` con el sobre de error, `code` `INVALID_REFRESH_TOKEN` y `data` nulo, sin emitir tokens

#### Scenario: El tope no se reinicia al renovar
- **WHEN** una cuenta privilegiada renueva su sesión varias veces seguidas
- **THEN** cada credencial renovable nueva conserva el instante de inicio de la sesión original y el tope absoluto se mide siempre desde él

#### Scenario: La credencial renovable no excede el tope
- **WHEN** a una cuenta privilegiada le quedan menos de 15 minutos para cumplir el tope absoluto y renueva su sesión
- **THEN** la credencial renovable nueva vence en el instante en que se cumple el tope, no 15 minutos después

#### Scenario: Cuenta ascendida con una sesión de usuario común
- **WHEN** una cuenta que inició sesión sin rol privilegiado recibe un rol privilegiado y renueva su sesión con una credencial de más de 15 minutos de antigüedad
- **THEN** el sistema responde `401` con el sobre de error, `code` `INVALID_REFRESH_TOKEN` y `data` nulo

#### Scenario: Cuentas no privilegiadas sin cambios
- **WHEN** una cuenta sin rol privilegiado inicia o renueva su sesión
- **THEN** el token de acceso vence en 1 hora, la credencial renovable vence a los 7 días y la sesión no tiene tope absoluto

#### Scenario: Sesiones anteriores al cambio
- **WHEN** una cuenta privilegiada renueva una sesión iniciada antes de que existiera el tope absoluto
- **THEN** el sistema toma la fecha de creación de esa credencial como inicio de la sesión

### Requirement: Configuración de la sesión privilegiada
El sistema SHALL tomar la inactividad máxima, la duración absoluta y la vigencia del token de acceso de las cuentas privilegiadas de la configuración del servicio, y SHALL negarse a iniciar cuando los valores no sean coherentes.

#### Scenario: Valores por defecto
- **WHEN** el servicio inicia sin configurar los valores de sesión privilegiada
- **THEN** usa 15 minutos de inactividad, 8 horas de duración absoluta y 5 minutos de vigencia del token de acceso

#### Scenario: Valores incoherentes
- **WHEN** el servicio inicia con un valor de sesión privilegiada que no es positivo, con una inactividad menor o igual a la vigencia del token de acceso, o con una duración absoluta menor que la inactividad
- **THEN** el inicio falla con un mensaje que nombra las propiedades afectadas

### Requirement: Roles administrativos desde la cuenta actual
El sistema SHALL decidir el acceso a las rutas `/api/admin/**` con los roles que la cuenta tiene en el momento de la petición y NO SHALL usar los roles incluidos en el token de acceso, de modo que quitar o cambiar un rol surta efecto en la siguiente petición.

#### Scenario: Rol retirado
- **WHEN** una cuenta con un token de acceso vigente que declara `ADMIN` pierde ese rol y pide una ruta `/api/admin/**`
- **THEN** el sistema responde `403` con el sobre de error, `code` `ACCESS_DENIED` y `data` nulo

#### Scenario: Rol otorgado
- **WHEN** una cuenta recibe el rol `MODERATOR` y pide una ruta `/api/admin/**` con un token de acceso emitido antes del cambio
- **THEN** el sistema atiende la petición según los roles actuales de la cuenta

#### Scenario: Cuenta sin rol administrativo
- **WHEN** una cuenta sin `ADMIN` ni `MODERATOR` pide una ruta `/api/admin/**`
- **THEN** el sistema responde `403` con el sobre de error, `code` `ACCESS_DENIED` y `data` nulo

#### Scenario: Sin sesión válida
- **WHEN** un cliente pide una ruta `/api/admin/**` sin token de acceso, con uno vencido o de una cuenta que no está activa
- **THEN** el sistema responde `401` con el sobre de error, `code` `UNAUTHENTICATED` y `data` nulo

### Requirement: Sesión vencida en la interfaz
La interfaz SHALL, cuando el servidor rechaza la renovación de una sesión que existía, eliminar la sesión local, llevar a la persona al inicio de sesión conservando la ruta a la que intentaba entrar y mostrar un mensaje que indique que la sesión venció. NO SHALL mostrar ese mensaje a quien no tenía sesión ni en otras visitas al inicio de sesión.

#### Scenario: Vence durante el uso
- **WHEN** una petición recibe `401`, la interfaz intenta renovar la sesión y el servidor la rechaza
- **THEN** la interfaz elimina la sesión local, lleva al inicio de sesión con la ruta actual como ruta de origen y muestra el mensaje de sesión vencida con `role="status"`

#### Scenario: Vence con la página abierta sin actividad
- **WHEN** la persona vuelve a usar una pantalla abierta cuya sesión venció por inactividad y la siguiente petición es rechazada
- **THEN** la interfaz actúa igual que en un vencimiento durante el uso

#### Scenario: Restauración al recargar
- **WHEN** la persona recarga la página y el servidor rechaza la renovación de la credencial guardada
- **THEN** la interfaz elimina la sesión local y, al llegar al inicio de sesión, muestra el mensaje de sesión vencida

#### Scenario: Reingreso
- **WHEN** la persona inicia sesión de nuevo tras el vencimiento
- **THEN** la interfaz la lleva a la ruta de origen conservada

#### Scenario: Visitante sin sesión
- **WHEN** una persona sin sesión recibe `401` en una petición
- **THEN** la interfaz no muestra el mensaje de sesión vencida

#### Scenario: Visita normal al inicio de sesión
- **WHEN** la persona abre el inicio de sesión por cualquier otro camino
- **THEN** la interfaz no muestra el mensaje de sesión vencida
