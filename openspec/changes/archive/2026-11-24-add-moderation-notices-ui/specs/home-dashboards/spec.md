# Spec Delta

## MODIFIED Requirements

### Requirement: Dashboard de usuario
El dashboard de usuario SHALL mostrar, cada una en su propia sección: las ofertas propias más recientes con su estado, las postulaciones propias más recientes con su estado, el estado del perfil laboral, los avisos de moderación más recientes y los accesos rápidos a publicar una oferta, verificar la empresa y buscar trabajadores. Cada sección SHALL cargar de forma independiente, con su estado de carga, su estado vacío y su error, y la falla de una NO SHALL impedir mostrar las demás.

#### Scenario: Mis ofertas
- **WHEN** la persona tiene ofertas
- **THEN** la sección lista las cinco más recientes con su título y estado, el total de ofertas y un enlace a `/my-offers` para verlas todas

#### Scenario: Mis postulaciones
- **WHEN** la persona tiene postulaciones
- **THEN** la sección lista las cinco más recientes con el título de la oferta y su estado, el total y un enlace a `/my-applications`

#### Scenario: Sin ofertas ni postulaciones
- **WHEN** la persona no tiene ofertas, o no tiene postulaciones
- **THEN** la sección correspondiente muestra un estado vacío con un enlace a publicar una oferta o a explorar oportunidades

#### Scenario: Perfil laboral inexistente
- **WHEN** `GET /api/profiles/me` devuelve `data` nulo
- **THEN** la sección indica que aún no hay perfil laboral y ofrece «Crear mi perfil laboral», que abre `/job-profile`

#### Scenario: Perfil laboral existente
- **WHEN** `GET /api/profiles/me` devuelve el perfil
- **THEN** la sección indica si el perfil está disponible y si es visible para las empresas, y ofrece «Editar mi perfil laboral», que abre `/job-profile`

#### Scenario: Avisos de moderación
- **WHEN** la persona tiene avisos
- **THEN** la sección lista los cinco más recientes de `GET /api/notifications/mine` con su rótulo en español, su motivo y su fecha, distingue los nuevos de los leídos y ofrece un enlace a `/notices` para verlos todos

#### Scenario: Sin avisos
- **WHEN** la persona no tiene avisos
- **THEN** la sección lo indica con un estado vacío

#### Scenario: Accesos rápidos
- **WHEN** la persona ve el dashboard
- **THEN** la interfaz ofrece accesos a `/publish-offer`, `/company-verification` y `/workers`

#### Scenario: Una sección falla
- **WHEN** falla la carga de una sección, por ejemplo la de avisos
- **THEN** esa sección muestra su error y las demás se muestran con normalidad

#### Scenario: Carga independiente
- **WHEN** el dashboard abre
- **THEN** cada sección muestra su propio estado de carga con texto contextual y se rellena cuando llegan sus datos, sin esperar a las demás

### Requirement: Navegación global
La interfaz SHALL envolver las pantallas de la persona usuaria (`/`, `/offers`, `/offers/{id}`, `/publish-offer`, `/offers/edit/{id}`, `/my-offers`, `/offers/{id}/applications`, `/my-applications`, `/workers`, `/job-profile`, `/account`, `/company-verification` y `/notices`) en un layout con una cabecera común, y esas pantallas NO SHALL repetir su propia cabecera. Las pantallas de autenticación y las administrativas conservan la suya.

#### Scenario: Cabecera sin sesión
- **WHEN** una persona sin sesión abre una pantalla con el layout
- **THEN** la cabecera ofrece la marca (que abre `/`), «Oportunidades», «Iniciar sesión» y «Crear cuenta», y no ofrece enlaces que exigen sesión ni «Cerrar sesión»

#### Scenario: Cabecera con sesión
- **WHEN** una persona con sesión abre una pantalla con el layout
- **THEN** la cabecera ofrece la marca, «Oportunidades», «Publicar oferta», «Mis ofertas», «Mis postulaciones», «Mi perfil laboral», «Buscar trabajadores», «Avisos», «Mi cuenta» y «Cerrar sesión»

#### Scenario: Indicador de avisos sin leer
- **WHEN** una persona con sesión tiene avisos sin leer según `GET /api/notifications/mine/unread-count`
- **THEN** el enlace «Avisos» de la cabecera muestra la cantidad de avisos sin leer, con un texto accesible que la nombra (por ejemplo «3 avisos sin leer»), y abre `/notices`

#### Scenario: Sin avisos sin leer
- **WHEN** la persona no tiene avisos sin leer
- **THEN** el enlace «Avisos» se muestra sin indicador

#### Scenario: Falla el conteo
- **WHEN** falla `GET /api/notifications/mine/unread-count`
- **THEN** la cabecera muestra «Avisos» sin indicador y el resto de la navegación sigue funcionando sin mostrar un error

#### Scenario: Enlace de moderación
- **WHEN** una persona cuyos roles de `GET /api/me` incluyen `ADMIN` o `MODERATOR` abre una pantalla con el layout
- **THEN** la cabecera ofrece «Moderación», que abre `/admin/offers`

#### Scenario: Una sola cabecera
- **WHEN** una persona abre cualquiera de las pantallas del layout
- **THEN** la página muestra una sola cabecera de navegación

#### Scenario: Cabecera adaptable
- **WHEN** la pantalla es estrecha
- **THEN** la navegación sigue accesible sin desbordar horizontalmente la página
