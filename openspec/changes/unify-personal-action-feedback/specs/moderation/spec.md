# Spec Delta

## MODIFIED Requirements

### Requirement: Reportar al postulante desde las postulaciones recibidas
La pantalla de postulaciones recibidas SHALL ofrecer a la empresa titular reportar a cada postulante (objetivo `USER` con su `applicantId`), con categorías de usuarios.

#### Scenario: Reportar a un postulante
- **WHEN** la empresa elige «Reportar» en la fila de un postulante, una categoría y envía
- **THEN** la interfaz envía `POST /reports` con `targetType` `USER` y el `applicantId` de esa fila

#### Scenario: Un formulario por fila
- **WHEN** la empresa abre el diálogo de reportar de un postulante, lo cancela y abre el de otro
- **THEN** el segundo nace sin categoría ni explicación, y el envío de una fila no cambia el estado de las demás

### Requirement: Formulario de reporte
El formulario de reporte SHALL abrirse en el diálogo de acción, con la categoría como campo propio, solo con las categorías del tipo de objetivo y su rótulo en español, y la explicación como motivo: hasta 1000 caracteres con contador, obligatoria cuando la categoría es «Otro (indicar)» y opcional en las demás. Los errores de campo SHALL mostrarse bajo su campo.

#### Scenario: Categorías según el objetivo
- **WHEN** el diálogo es de una oferta
- **THEN** ofrece oferta sospechosa, información falsa, contenido inapropiado, posible estafa, spam, contenido prohibido, datos personales y otro
- **AND** si es de una cuenta ofrece suplantación, acoso, comportamiento sospechoso, intento de estafa, datos personales y otro

#### Scenario: Abrir el diálogo
- **WHEN** una persona elige «Reportar oferta» o «Reportar al autor»
- **THEN** se abre el diálogo con el nombre de la acción como título, una línea que dice que el equipo lo revisará y que la persona recibirá un aviso cuando se resuelva, el selector de categoría, la explicación opcional con su contador, «Cancelar» y el botón «Reportar»; la pantalla no muestra ningún formulario inline

#### Scenario: Categoría sin elegir
- **WHEN** el diálogo se abre o la persona vuelve a «Elige una categoría»
- **THEN** el botón «Reportar» queda deshabilitado hasta que elija una categoría

#### Scenario: Otro sin explicación antes de enviar
- **WHEN** la persona elige «Otro (indicar)», deja la explicación vacía o en blanco y confirma
- **THEN** el diálogo muestra «Indica de qué se trata» bajo la explicación y no llama al servidor

#### Scenario: Explicación opcional
- **WHEN** la persona elige una categoría distinta de «Otro (indicar)» y confirma sin explicación
- **THEN** el reporte se envía sin explicación, y el campo muestra «(opcional)»

#### Scenario: Error de campo del servidor
- **WHEN** el servidor responde `400` con `details` para `category` o `explanation`
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones y conserva la categoría y la explicación escritas

#### Scenario: Envío en curso
- **WHEN** el diálogo se está enviando
- **THEN** sus campos y su botón quedan deshabilitados con el texto «Enviando…», no se puede cerrar y vuelven a estar disponibles cuando el servidor responde con un error

#### Scenario: Un diálogo por objetivo
- **WHEN** la persona abre el diálogo de reportar la oferta, lo cancela y abre el de reportar al autor
- **THEN** el segundo nace sin la categoría ni la explicación del primero

### Requirement: Resultado del reporte en la interfaz
La interfaz SHALL informar el envío con un toast que indique que el equipo lo revisará y que la persona recibirá un aviso cuando se resuelva, SHALL sustituir la acción de esa pantalla por un marcador que impida reportar de nuevo lo mismo, y SHALL explicar cada error conocido del servidor dentro del diálogo, junto a sus botones.

#### Scenario: Reporte enviado
- **WHEN** el servidor responde `201` al reporte
- **THEN** el diálogo se cierra, se muestra el toast «Reporte enviado. Lo revisaremos y te avisaremos cuando se resuelva.» y el botón de reportar se sustituye por el marcador «Reporte enviado · en revisión», que no ofrece enviar el mismo reporte en esa pantalla

#### Scenario: Reporte duplicado
- **WHEN** el servidor responde `409` con `code` `REPORT_ALREADY_OPEN`
- **THEN** el diálogo se cierra sin mostrar un error, se muestra el toast informativo «Ya reportaste esto y sigue en revisión.» y el botón se sustituye por el marcador «Ya reportado · en revisión»

#### Scenario: Cuenta no habilitada
- **WHEN** el servidor responde `403` con `code` `VERIFIED_ACCOUNT_REQUIRED`
- **THEN** el diálogo sigue abierto con «Verifica tu cuenta para reportar» junto a sus botones

#### Scenario: Reporte a la propia cuenta
- **WHEN** el servidor responde `400` con `code` `CANNOT_REPORT_OWN_ACCOUNT`
- **THEN** el diálogo sigue abierto con «No puedes reportar tu propia cuenta» junto a sus botones

#### Scenario: Objetivo que ya no existe o error inesperado
- **WHEN** el servidor responde `404` con `code` `REPORTED_OFFER_NOT_FOUND` o `REPORTED_USER_NOT_FOUND`, o cualquier otro error
- **THEN** el diálogo muestra el mensaje del servidor, o «No fue posible enviar el reporte» si no hay uno, junto a sus botones, y sigue abierto para reintentar con lo escrito

#### Scenario: El marcador es de esa acción
- **WHEN** la pantalla muestra dos acciones de reportar, por ejemplo la oferta y su autor, y la persona reporta la oferta
- **THEN** solo la acción de la oferta se sustituye por el marcador y la del autor sigue disponible

#### Scenario: Sin mensaje fijo
- **WHEN** el reporte se envía
- **THEN** la pantalla no deja un mensaje fijo de resultado: el aviso es el toast y el marcador
