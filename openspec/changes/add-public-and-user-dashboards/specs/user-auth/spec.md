# Spec Delta

## MODIFIED Requirements

### Requirement: Destino por defecto de la interfaz
La interfaz SHALL usar la página de inicio (`/`) como destino por defecto: tras un inicio de sesión sin ruta de origen, y cuando redirige a una persona fuera de una pantalla que no puede usar.

#### Scenario: Inicio de sesión sin ruta de origen
- **WHEN** la persona inicia sesión sin haber sido enviada desde una ruta protegida
- **THEN** la interfaz la lleva a `/`

#### Scenario: Inicio de sesión con ruta de origen
- **WHEN** la persona fue enviada al inicio de sesión desde una ruta protegida
- **THEN** la interfaz la devuelve a esa ruta tras iniciar sesión

#### Scenario: Persona con sesión en una pantalla de invitados
- **WHEN** una persona con sesión abre el inicio de sesión, el registro o la recuperación de contraseña
- **THEN** la interfaz la redirige a `/`

#### Scenario: Persona sin permiso de administración
- **WHEN** una persona sin rol administrativo, o cuya sesión no puede verificarse, abre una ruta de administración
- **THEN** la interfaz la redirige a `/`

#### Scenario: Ruta inexistente
- **WHEN** una persona abre una ruta que no existe
- **THEN** la interfaz la redirige a `/`

### Requirement: Cierre de sesión en la interfaz
La interfaz SHALL ofrecer la acción "Cerrar sesión" a toda persona autenticada, en la cabecera de navegación global y en la cabecera de las pantallas administrativas, y NO SHALL mostrarla a quien no tiene sesión. Al ejecutarla, la interfaz SHALL solicitar la revocación de la credencial renovable, eliminar la sesión local y llevar a la persona a la pantalla por defecto (`/`), aunque la revocación falle.

#### Scenario: Acción visible con sesión
- **WHEN** una persona autenticada abre una pantalla que ofrece la acción
- **THEN** la interfaz muestra "Cerrar sesión"

#### Scenario: Acción oculta sin sesión
- **WHEN** una persona sin sesión abre una pantalla que ofrece la acción
- **THEN** la interfaz no muestra "Cerrar sesión"

#### Scenario: Cierre exitoso
- **WHEN** la persona activa "Cerrar sesión" y el servidor revoca la credencial
- **THEN** la interfaz elimina la sesión local y la lleva a `/`, donde ve el dashboard público

#### Scenario: Falla la revocación
- **WHEN** la persona activa "Cerrar sesión" y el servidor no responde o devuelve un error
- **THEN** la interfaz elimina igualmente la sesión local y la lleva a `/`

#### Scenario: Cierre en curso
- **WHEN** la persona activa "Cerrar sesión" mientras ya hay un cierre en curso
- **THEN** la interfaz no envía una segunda solicitud

#### Scenario: Pantallas protegidas tras cerrar sesión
- **WHEN** la persona intenta volver a una ruta protegida después de cerrar sesión
- **THEN** la interfaz la envía al inicio de sesión

### Requirement: Acceso a la sección administrativa desde la interfaz
La interfaz SHALL mostrar el enlace «Moderación», que lleva a `/admin/offers`, en la cabecera de navegación global solo a una persona con sesión cuyos roles, leídos de `GET /api/me`, incluyan `ADMIN` o `MODERATOR`. La interfaz NO SHALL mostrarlo en ningún otro caso. El control de acceso a las rutas administrativas SHALL seguir a cargo del servidor y de la protección de rutas.

#### Scenario: Enlace para administrador o moderador
- **WHEN** una persona con rol `ADMIN` o `MODERATOR` abre una pantalla con la cabecera de navegación global
- **THEN** la cabecera muestra «Moderación» y al activarlo la interfaz abre `/admin/offers`

#### Scenario: Sin enlace para otros roles
- **WHEN** una persona cuyos roles no incluyen `ADMIN` ni `MODERATOR` (por ejemplo `USER` o `EMPLOYER`) abre una pantalla con la cabecera de navegación global
- **THEN** la cabecera no muestra «Moderación»

#### Scenario: Sin enlace sin sesión
- **WHEN** una persona sin sesión abre una pantalla con la cabecera de navegación global
- **THEN** la cabecera no muestra «Moderación» y la interfaz no consulta `GET /api/me`

#### Scenario: Falla la consulta del perfil
- **WHEN** `GET /api/me` falla al decidir si mostrar el enlace
- **THEN** la cabecera no muestra «Moderación» y el resto de la página funciona con normalidad

#### Scenario: Cabecera administrativa sin cambios en el destino del login
- **WHEN** una persona con rol administrativo inicia sesión
- **THEN** la interfaz la lleva a `/`, desde donde puede entrar a la sección con «Moderación»
