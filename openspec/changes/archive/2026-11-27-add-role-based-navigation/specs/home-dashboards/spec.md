# Spec Delta

## MODIFIED Requirements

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
