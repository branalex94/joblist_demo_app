# Spec Delta

## MODIFIED Requirements

### Requirement: Cierre de oferta desde la interfaz
La página «Mis ofertas» SHALL ofrecer al autor la acción «Cerrar oferta (vacante cubierta)» en sus ofertas activas, que SHALL abrir el diálogo de acción como confirmación, y SHALL mostrar el estado `CLOSED` como «Vacante cerrada». El resultado SHALL informarse con un toast; la tarjeta NO SHALL llevar una confirmación inline.

#### Scenario: Autor confirma el cierre
- **WHEN** el autor activa «Cerrar oferta (vacante cubierta)» y confirma en el diálogo «Cerrar la oferta «<título>»»
- **THEN** la página envía `POST /offers/{offerId}/close`, cierra el diálogo, muestra la oferta como «Vacante cerrada» con la respuesta del servidor, muestra el toast «Se cerró la oferta «<título>».» y deja de ofrecer «Editar» y «Cerrar oferta» sobre ella

#### Scenario: Autor cancela la confirmación
- **WHEN** el autor activa «Cerrar oferta (vacante cubierta)» y cancela o pulsa Escape
- **THEN** no se envía ninguna solicitud, no se muestra un toast y la oferta sigue activa

#### Scenario: El diálogo explica la consecuencia
- **WHEN** el autor activa «Cerrar oferta (vacante cubierta)»
- **THEN** el diálogo no pide motivo, dice que las postulaciones abiertas pasarán a «Oferta cerrada» y que la acción no se puede deshacer, da el foco inicial a «Cancelar» y su botón de confirmar es de tono destructivo

#### Scenario: Cierre en curso
- **WHEN** la solicitud de cierre está en curso
- **THEN** el diálogo muestra «Enviando…», deshabilita sus botones y no se puede cerrar, y la acción de las ofertas queda deshabilitada

#### Scenario: El servidor rechaza el cierre
- **WHEN** el servidor responde un error al cierre, por ejemplo `OFFER_STATE_INVALID`
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones, sin bloquearse, y la oferta conserva el estado que tenía

#### Scenario: Oferta que no es activa
- **WHEN** la oferta está pendiente de revisión, inactiva, rechazada, oculta o cerrada
- **THEN** no se ofrece «Cerrar oferta (vacante cubierta)» sobre ella

### Requirement: Ubicación de los errores en el formulario de publicación
El formulario de publicación y edición de ofertas SHALL mostrar cada error de un campo debajo de ese campo y SHALL mostrar el error general del envío y el aviso para verificar la empresa inmediatamente encima del botón de envío. El resultado de un guardado exitoso SHALL informarse con un toast.

#### Scenario: Error de validación del servidor con detalle por campo
- **WHEN** el servidor responde `400 VALIDATION_FAILED` con `details` para un campo del formulario, por ejemplo `contactEmail`
- **THEN** el mensaje de ese detalle se muestra debajo del campo correspondiente

#### Scenario: Error general del envío
- **WHEN** el servidor responde un error que no corresponde a un campo, por ejemplo un `409` o un fallo de red
- **THEN** el mensaje se muestra inmediatamente encima del botón de envío con `role="alert"`, no en la parte superior de la página

#### Scenario: Se requiere empresa verificada
- **WHEN** el servidor responde `403 VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`
- **THEN** el mensaje y el enlace «Verificar mi empresa» se muestran inmediatamente encima del botón de envío

#### Scenario: Guardado exitoso
- **WHEN** el servidor acepta la oferta
- **THEN** se muestra un toast con el estado de la oferta («La oferta quedó en estado <estado>.») y el formulario no deja un mensaje fijo de éxito

#### Scenario: Un nuevo envío limpia los errores anteriores
- **WHEN** la persona vuelve a enviar el formulario
- **THEN** desaparecen los errores del servidor del envío anterior, tanto los de campo como el general

#### Scenario: Campo obligatorio vacío o inválido
- **WHEN** la persona deja vacío o inválido un campo obligatorio después de haberlo tocado
- **THEN** se muestra un mensaje debajo de ese campo, el botón de envío queda deshabilitado y no se envía ninguna solicitud

#### Scenario: La persona edita un campo con error del servidor
- **WHEN** un campo muestra un error devuelto por el servidor y la persona cambia su valor
- **THEN** ese error del servidor desaparece

### Requirement: Formulario de publicación sin listado de ofertas propias
La pantalla de publicación y edición de ofertas (`/publish-offer` y `/offers/edit/{offerId}`) NO SHALL listar las ofertas propias, y tras un guardado exitoso SHALL ofrecer el enlace «Ver mis ofertas», que abre `/my-offers`, como enlace persistente de la pantalla porque el toast del resultado no lleva enlaces.

#### Scenario: Abrir el formulario de publicación
- **WHEN** una persona con ofertas abre `/publish-offer`
- **THEN** la pantalla muestra solo el formulario, sin la lista de sus ofertas, y no consulta `GET /offers/mine`

#### Scenario: Guardado exitoso
- **WHEN** el servidor acepta la oferta publicada o editada
- **THEN** se muestra el toast de éxito y la pantalla ofrece el enlace «Ver mis ofertas», que abre `/my-offers`, y no lo muestra antes del primer guardado exitoso
