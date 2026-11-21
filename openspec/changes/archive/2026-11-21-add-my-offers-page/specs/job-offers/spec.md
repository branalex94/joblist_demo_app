# Spec Delta

## ADDED Requirements

### Requirement: Página «Mis ofertas»
La interfaz SHALL ofrecer a toda persona con sesión la página «Mis ofertas» (`/my-offers`), que consulta `GET /offers/mine` y lista todas sus ofertas, de la más reciente a la más antigua, con su título, tipo, estado y municipio, y las acciones que permite el estado de cada una.

#### Scenario: Persona con ofertas
- **WHEN** una persona con ofertas abre `/my-offers`
- **THEN** la página lista todas sus ofertas, con su título, tipo, estado y municipio, de la más reciente a la más antigua

#### Scenario: Persona sin ofertas
- **WHEN** una persona sin ofertas abre `/my-offers`
- **THEN** la página muestra un estado vacío con el enlace «Publicar oferta», que abre `/publish-offer`

#### Scenario: Persona sin sesión
- **WHEN** una persona sin sesión abre `/my-offers`
- **THEN** la interfaz la lleva al inicio de sesión con `/my-offers` como ruta de origen

#### Scenario: Carga en curso
- **WHEN** la consulta de las ofertas está en curso
- **THEN** la página muestra un estado de carga con texto contextual

#### Scenario: Falla la carga
- **WHEN** la consulta de las ofertas falla
- **THEN** la página deja de mostrar el estado de carga y muestra el error, sin bloquearse

#### Scenario: Editar una oferta
- **WHEN** la oferta no está cerrada
- **THEN** la página ofrece «Editar», que abre `/offers/edit/{offerId}`

#### Scenario: Acceso a las postulaciones
- **WHEN** la oferta está activa o cerrada
- **THEN** la página ofrece «Postulaciones», que abre `/offers/{offerId}/applications`

### Requirement: Filtro por estado en «Mis ofertas»
La página «Mis ofertas» SHALL permitir filtrar la lista por estado, entre «Todas» y los estados presentes en las ofertas de la persona, sin hacer una nueva consulta al servidor.

#### Scenario: Filtrar por un estado
- **WHEN** la persona elige un estado en el filtro
- **THEN** la lista muestra solo las ofertas con ese estado y no se envía ninguna solicitud

#### Scenario: Volver a todas
- **WHEN** la persona elige «Todas»
- **THEN** la lista vuelve a mostrar todas sus ofertas

#### Scenario: Ninguna oferta con el estado elegido
- **WHEN** una oferta cambia de estado y ya no quedan ofertas con el estado elegido, por ejemplo al cerrar la última activa
- **THEN** la página indica que no hay ofertas con ese estado y ofrece volver a «Todas»

### Requirement: Formulario de publicación sin listado de ofertas propias
La pantalla de publicación y edición de ofertas (`/publish-offer` y `/offers/edit/{offerId}`) NO SHALL listar las ofertas propias, y tras un guardado exitoso SHALL ofrecer el enlace «Ver mis ofertas», que abre `/my-offers`.

#### Scenario: Abrir el formulario de publicación
- **WHEN** una persona con ofertas abre `/publish-offer`
- **THEN** la pantalla muestra solo el formulario, sin la lista de sus ofertas, y no consulta `GET /offers/mine`

#### Scenario: Guardado exitoso
- **WHEN** el servidor acepta la oferta publicada o editada
- **THEN** el mensaje de éxito incluye el enlace «Ver mis ofertas», que abre `/my-offers`

## MODIFIED Requirements

### Requirement: Cierre de oferta desde la interfaz
La página «Mis ofertas» SHALL ofrecer al autor la acción «Cerrar oferta (vacante cubierta)» en sus ofertas activas, con una confirmación en la misma página, y SHALL mostrar el estado `CLOSED` como «Vacante cerrada».

#### Scenario: Autor confirma el cierre
- **WHEN** el autor activa «Cerrar oferta (vacante cubierta)» y confirma
- **THEN** la página envía `POST /offers/{offerId}/close`, muestra la oferta como «Vacante cerrada» con la respuesta del servidor y deja de ofrecer «Editar» y «Cerrar oferta» sobre ella

#### Scenario: Autor cancela la confirmación
- **WHEN** el autor activa «Cerrar oferta (vacante cubierta)» y cancela
- **THEN** no se envía ninguna solicitud y la oferta sigue activa

#### Scenario: Cierre en curso
- **WHEN** la solicitud de cierre está en curso
- **THEN** la acción de la oferta queda deshabilitada y se muestra un estado de carga con texto contextual

#### Scenario: El servidor rechaza el cierre
- **WHEN** el servidor responde un error al cierre, por ejemplo `OFFER_STATE_INVALID`
- **THEN** la página muestra el mensaje del servidor junto a esa oferta, sin bloquearse, y la oferta conserva el estado que tenía

#### Scenario: Oferta que no es activa
- **WHEN** la oferta está pendiente de revisión, inactiva, rechazada, oculta o cerrada
- **THEN** no se ofrece «Cerrar oferta (vacante cubierta)» sobre ella

### Requirement: Postulaciones de una oferta cerrada en la interfaz
La página «Mis ofertas» SHALL seguir ofreciendo al autor el acceso a las postulaciones de una oferta mientras esté activa o cerrada.

#### Scenario: Oferta cerrada con postulaciones
- **WHEN** el autor ve una oferta cerrada
- **THEN** conserva el enlace «Postulaciones», que lleva a las postulaciones de esa oferta
