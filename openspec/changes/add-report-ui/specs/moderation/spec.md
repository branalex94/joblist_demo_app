## ADDED Requirements

### Requirement: Quién ve la acción de reportar
La interfaz SHALL mostrar «Reportar» solo a una persona con sesión, cuenta activa y teléfono verificado que no sea el titular del objetivo. Con sesión pero sin verificar SHALL mostrar «Verifica tu cuenta para reportar» y a un visitante SHALL ofrecerle iniciar sesión.

#### Scenario: Cuenta verificada
- **WHEN** una cuenta activa y verificada abre una oferta ajena
- **THEN** ve las acciones «Reportar oferta» y «Reportar al autor»

#### Scenario: Titular del objetivo
- **WHEN** la persona autora abre su propia oferta
- **THEN** no ve «Reportar oferta» ni «Reportar al autor»

#### Scenario: Cuenta sin verificar
- **WHEN** una cuenta con sesión pero sin teléfono verificado, o no activa, abre una oferta
- **THEN** en lugar de «Reportar» ve el aviso «Verifica tu cuenta para reportar», sin formulario

#### Scenario: Visitante
- **WHEN** un visitante abre una oferta
- **THEN** en lugar de «Reportar» ve un enlace para iniciar sesión

#### Scenario: Una sola consulta de la cuenta por pantalla
- **WHEN** una pantalla muestra varias acciones de reportar, como la lista de postulaciones recibidas
- **THEN** la cuenta se consulta una sola vez con `GET /me` y todas las acciones usan ese resultado

### Requirement: Reportar la oferta y a su autor desde el detalle
El detalle de una oferta SHALL ofrecer reportar la oferta (objetivo `OFFER` con el id de la oferta) y reportar a su autor (objetivo `USER` con el `authorId` de la oferta), cada uno con su propio formulario.

#### Scenario: Reportar la oferta
- **WHEN** una cuenta verificada elige «Reportar oferta», una categoría de ofertas y envía
- **THEN** la interfaz envía `POST /reports` con `targetType` `OFFER` y el id de la oferta

#### Scenario: Reportar al autor
- **WHEN** una cuenta verificada elige «Reportar al autor», una categoría de usuarios y envía
- **THEN** la interfaz envía `POST /reports` con `targetType` `USER` y el `authorId` de la oferta

### Requirement: Reportar al postulante desde las postulaciones recibidas
La pantalla de postulaciones recibidas SHALL ofrecer a la empresa titular reportar a cada postulante (objetivo `USER` con su `applicantId`), con categorías de usuarios.

#### Scenario: Reportar a un postulante
- **WHEN** la empresa elige «Reportar» en la fila de un postulante, una categoría y envía
- **THEN** la interfaz envía `POST /reports` con `targetType` `USER` y el `applicantId` de esa fila

#### Scenario: Un formulario por fila
- **WHEN** la empresa abre el formulario de un postulante y luego el de otro
- **THEN** cada fila conserva su propio estado y el envío de una no cambia el de las demás

### Requirement: Reportar la oferta desde Mis postulaciones
La pantalla de Mis postulaciones SHALL ofrecer a la persona postulada reportar la oferta de cada postulación (objetivo `OFFER` con su `offerId`).

#### Scenario: Reportar una oferta a la que se postuló
- **WHEN** la persona postulada elige «Reportar oferta» en una de sus postulaciones, una categoría de ofertas y envía
- **THEN** la interfaz envía `POST /reports` con `targetType` `OFFER` y el `offerId` de esa postulación

### Requirement: Formulario de reporte
El formulario de reporte SHALL ofrecer solo las categorías del tipo de objetivo, con su rótulo en español, y una explicación de hasta 1000 caracteres con contador, obligatoria cuando la categoría es «Otro (indicar)». Los errores de campo SHALL mostrarse bajo su campo.

#### Scenario: Categorías según el objetivo
- **WHEN** el formulario es de una oferta
- **THEN** ofrece oferta sospechosa, información falsa, contenido inapropiado, posible estafa, spam, contenido prohibido, datos personales y otro
- **AND** si es de una cuenta ofrece suplantación, acoso, comportamiento sospechoso, intento de estafa, datos personales y otro

#### Scenario: Otro sin explicación antes de enviar
- **WHEN** la persona elige «Otro (indicar)», deja la explicación vacía o en blanco y envía
- **THEN** el formulario muestra «Indica de qué se trata» bajo la explicación y no llama al servidor

#### Scenario: Error de campo del servidor
- **WHEN** el servidor responde `400` con `details` para `category` o `explanation`
- **THEN** el formulario muestra el mensaje bajo ese campo y conserva lo escrito

#### Scenario: Envío en curso
- **WHEN** el formulario se está enviando
- **THEN** sus campos y su botón quedan deshabilitados con el texto «Enviando…» y vuelven a estar disponibles cuando el servidor responde, con éxito o con error

### Requirement: Resultado del reporte en la interfaz
La interfaz SHALL confirmar el envío con un mensaje que indique que el equipo lo revisará y que la persona recibirá un aviso cuando se resuelva, y SHALL explicar cada error conocido del servidor junto al botón de envío.

#### Scenario: Reporte enviado
- **WHEN** el servidor responde `201` al reporte
- **THEN** el formulario se cierra, se muestra «Reporte enviado. Lo revisaremos y te avisaremos cuando se resuelva» y la acción no vuelve a ofrecer enviar el mismo reporte en esa pantalla

#### Scenario: Reporte duplicado
- **WHEN** el servidor responde `409` con `code` `REPORT_ALREADY_OPEN`
- **THEN** la interfaz muestra «Ya reportaste esto y sigue en revisión» como aviso informativo y no como fallo

#### Scenario: Cuenta no habilitada
- **WHEN** el servidor responde `403` con `code` `VERIFIED_ACCOUNT_REQUIRED`
- **THEN** la interfaz muestra «Verifica tu cuenta para reportar» junto al botón de envío

#### Scenario: Reporte a la propia cuenta
- **WHEN** el servidor responde `400` con `code` `CANNOT_REPORT_OWN_ACCOUNT`
- **THEN** la interfaz muestra «No puedes reportar tu propia cuenta» junto al botón de envío

#### Scenario: Objetivo que ya no existe o error inesperado
- **WHEN** el servidor responde `404` con `code` `REPORTED_OFFER_NOT_FOUND` o `REPORTED_USER_NOT_FOUND`, o cualquier otro error
- **THEN** la interfaz muestra el mensaje del servidor, o «No fue posible enviar el reporte» si no hay uno, junto al botón de envío, y el formulario sigue disponible para reintentar
