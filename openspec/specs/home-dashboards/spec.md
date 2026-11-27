# home-dashboards Specification

## Purpose
Define la página de inicio de la interfaz: el dashboard público para quien no tiene sesión, el dashboard de la persona registrada y la navegación global que comparten las pantallas de la persona usuaria.

## Requirements

### Requirement: Ruta raíz como página de inicio
La interfaz SHALL servir la página de inicio en `/` y SHALL mostrar el dashboard público a quien no tiene sesión y el dashboard de usuario a quien la tiene. La ruta SHALL ser accesible sin sesión. La guía de diseño NO SHALL ser la página de inicio.

#### Scenario: Sin sesión
- **WHEN** una persona sin sesión abre `/`
- **THEN** la interfaz muestra el dashboard público y no consulta `GET /api/offers/mine`, `GET /api/applications/mine`, `GET /api/profiles/me` ni `GET /api/notifications/mine`

#### Scenario: Con sesión
- **WHEN** una persona con sesión abre `/`
- **THEN** la interfaz muestra el dashboard de usuario y no el público

#### Scenario: La sesión cambia con la página abierta
- **WHEN** la persona cierra sesión estando en `/`
- **THEN** la interfaz pasa a mostrar el dashboard público sin recargar la página

### Requirement: Dashboard público
El dashboard público SHALL ofrecer un buscador de palabras clave, las categorías, las ofertas más recientes y los llamados a crear una cuenta y a publicar una oferta. Las ofertas recientes SHALL ser las de `GET /api/offers` en su orden por defecto, y SHALL mostrar el título, el tipo, la categoría, el municipio y el salario cuando exista, con un enlace al detalle de cada una.

#### Scenario: Ofertas recientes
- **WHEN** una persona sin sesión abre `/` y existen ofertas activas
- **THEN** el dashboard lista las más recientes, cada una con su enlace a `/offers/{id}`, y un enlace «Ver todas las oportunidades» a `/offers`

#### Scenario: Sin ofertas
- **WHEN** no hay ofertas activas
- **THEN** el dashboard muestra un estado vacío que invita a publicar la primera oferta

#### Scenario: Buscar por palabras clave
- **WHEN** la persona escribe un texto en el buscador y lo envía
- **THEN** la interfaz abre `/offers` con ese texto como filtro `q`

#### Scenario: Elegir una categoría
- **WHEN** la persona activa una categoría
- **THEN** la interfaz abre `/offers` filtrada por esa categoría (`categoryId`)

#### Scenario: Llamados a la acción
- **WHEN** una persona sin sesión ve el dashboard
- **THEN** la interfaz ofrece «Crear cuenta», que abre `/register`, e «Iniciar sesión», que abre `/login`, y «Publicar oferta», que abre `/publish-offer` y la lleva al inicio de sesión con esa ruta de origen

#### Scenario: Una sección falla
- **WHEN** falla la carga de las ofertas recientes o de las categorías
- **THEN** esa sección muestra su error, el resto del dashboard sigue disponible y el buscador funciona

#### Scenario: Carga en curso
- **WHEN** las ofertas recientes o las categorías están cargando
- **THEN** la sección muestra un estado de carga con texto contextual y `aria-busy`

### Requirement: Dashboard de usuario
El dashboard de usuario SHALL mostrar, cada una en su propia sección: las ofertas propias más recientes con su estado, las postulaciones propias más recientes con su estado, el estado del perfil laboral, los avisos de moderación más recientes y los accesos rápidos a publicar una oferta, verificar la empresa y buscar trabajadores. La sección de postulaciones propias SHALL NOT mostrarse a una cuenta con rol `EMPLOYER`. Cada sección SHALL cargar de forma independiente, con su estado de carga, su estado vacío y su error, y la falla de una NO SHALL impedir mostrar las demás.

#### Scenario: Mis ofertas
- **WHEN** la persona tiene ofertas
- **THEN** la sección lista las cinco más recientes con su título y estado, el total de ofertas y un enlace a `/my-offers` para verlas todas

#### Scenario: Mis postulaciones
- **WHEN** una persona sin rol `EMPLOYER` tiene postulaciones
- **THEN** la sección lista las cinco más recientes con el título de la oferta y su estado, el total y un enlace a `/my-applications`

#### Scenario: Cuenta de empresa
- **WHEN** una persona con rol `EMPLOYER` abre el dashboard
- **THEN** no ve la sección de postulaciones, la interfaz no consulta `GET /api/applications/mine` y las demás secciones se muestran con normalidad

#### Scenario: Aún no se sabe si es empresa
- **WHEN** el dashboard aún está consultando la cuenta de la persona
- **THEN** la sección de postulaciones no se muestra ni consulta sus datos hasta saber que la cuenta no es de empresa

#### Scenario: No se pudo saber el rol
- **WHEN** falla `GET /api/me` al abrir el dashboard
- **THEN** la sección de postulaciones se muestra como a cualquier persona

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
La interfaz SHALL envolver las pantallas de la persona usuaria (`/`, `/offers`, `/offers/{id}`, `/publish-offer`, `/offers/edit/{id}`, `/my-offers`, `/offers/{id}/applications`, `/my-applications`, `/workers`, `/job-profile`, `/account`, `/company-verification` y `/notices`) en un layout con una cabecera común, y esas pantallas NO SHALL repetir su propia cabecera. Las pantallas de autenticación y las administrativas conservan la suya. Los enlaces de la cabecera SHALL depender del perfil de navegación de la persona, que se resuelve con los roles de su cuenta con esta precedencia: personal de moderación (`ADMIN` o `MODERATOR`), empresa (`EMPLOYER`) y persona común.

#### Scenario: Cabecera sin sesión
- **WHEN** una persona sin sesión abre una pantalla con el layout
- **THEN** la cabecera ofrece la marca (que abre `/`), «Oportunidades», «Iniciar sesión» y «Crear cuenta», y no ofrece enlaces que exigen sesión ni «Cerrar sesión»

#### Scenario: Cabecera con sesión
- **WHEN** una persona con sesión cuyos roles son solo `USER` abre una pantalla con el layout
- **THEN** la cabecera ofrece la marca, «Oportunidades», «Publicar oferta», «Mis ofertas», «Mis postulaciones», «Mi perfil laboral», «Buscar trabajadores», «Avisos», «Mi cuenta» y «Cerrar sesión»

#### Scenario: Cabecera de una cuenta de empresa
- **WHEN** una persona con rol `EMPLOYER`, sin rol de moderación, abre una pantalla con el layout
- **THEN** la cabecera ofrece la marca, «Oportunidades», «Publicar oferta», «Mis ofertas», «Buscar trabajadores», «Avisos», «Mi cuenta» y «Cerrar sesión», y no ofrece «Mis postulaciones» ni «Mi perfil laboral»

#### Scenario: Enlace de moderación
- **WHEN** una persona cuyos roles incluyen `ADMIN` o `MODERATOR` abre una pantalla con el layout
- **THEN** la cabecera ofrece la marca, «Oportunidades», «Moderación» (que abre `/admin/offers`), «Avisos», «Mi cuenta» y «Cerrar sesión», y no ofrece «Publicar oferta», «Mis ofertas», «Mis postulaciones», «Mi perfil laboral» ni «Buscar trabajadores»

#### Scenario: Una cuenta con varios roles
- **WHEN** una persona tiene a la vez el rol `EMPLOYER` y el rol `MODERATOR`
- **THEN** la cabecera usa el perfil del personal de moderación, que tiene precedencia sobre el de empresa

#### Scenario: Aún no se sabe si es empresa
- **WHEN** la cabecera aún está consultando la cuenta de la persona
- **THEN** ofrece solo los enlaces comunes a todo perfil con sesión («Oportunidades», «Avisos», «Mi cuenta» y «Cerrar sesión») y añade los propios del perfil cuando llegan los roles

#### Scenario: No se pudieron conocer los roles
- **WHEN** falla `GET /api/me` al cargar la cabecera de una persona con sesión
- **THEN** la cabecera ofrece los enlaces de una persona común y no muestra un error

#### Scenario: Cambian los roles de la cuenta
- **WHEN** la persona cierra sesión e inicia otra con una cuenta de otro perfil
- **THEN** la cabecera vuelve a consultar la cuenta y muestra los enlaces del nuevo perfil

#### Scenario: Indicador de avisos sin leer
- **WHEN** una persona con sesión tiene avisos sin leer según `GET /api/notifications/mine/unread-count`
- **THEN** el enlace «Avisos» de la cabecera muestra la cantidad de avisos sin leer, con un texto accesible que la nombra (por ejemplo «3 avisos sin leer»), y abre `/notices`

#### Scenario: Sin avisos sin leer
- **WHEN** la persona no tiene avisos sin leer
- **THEN** el enlace «Avisos» se muestra sin indicador

#### Scenario: Falla el conteo
- **WHEN** falla `GET /api/notifications/mine/unread-count`
- **THEN** la cabecera muestra «Avisos» sin indicador y el resto de la navegación sigue funcionando sin mostrar un error

#### Scenario: La navegación no bloquea las direcciones
- **WHEN** una persona abre por su dirección una pantalla cuyo enlace su perfil no ofrece, por ejemplo un moderador que abre `/publish-offer`
- **THEN** la interfaz abre la pantalla como hasta ahora, porque la cabecera es solo navegación y el control de acceso lo hacen los guards y el servidor

#### Scenario: Una sola cabecera
- **WHEN** una persona abre cualquiera de las pantallas del layout
- **THEN** la página muestra una sola cabecera de navegación

#### Scenario: Cabecera adaptable
- **WHEN** la pantalla es estrecha
- **THEN** la navegación sigue accesible sin desbordar horizontalmente la página

### Requirement: Guía de diseño solo en desarrollo
La interfaz SHALL registrar la guía de diseño en `/design-guide` únicamente en las compilaciones que no son de producción. La compilación de producción NO SHALL incluir esa ruta ni su componente.

#### Scenario: Compilación de desarrollo
- **WHEN** una persona abre `/design-guide` en una compilación de desarrollo
- **THEN** la interfaz muestra la guía de diseño

#### Scenario: Compilación de producción
- **WHEN** una persona abre `/design-guide` en la compilación de producción
- **THEN** la interfaz la redirige a `/`
