# Spec Delta

## ADDED Requirements

### Requirement: Cambio de estado de una postulación en la interfaz
La pantalla de postulaciones recibidas SHALL pedir una confirmación en el diálogo de acción para «Aceptar» y «No seleccionar», que no se pueden deshacer, SHALL hacer «Marcar en revisión» con un clic directo, e SHALL informar el resultado de cada una con un toast. La pantalla NO SHALL tener una señal de mensaje fijo para el resultado ni mezclar el error de una acción con el de carga.

#### Scenario: Aceptar con confirmación
- **WHEN** la empresa elige «Aceptar» en la postulación de Ana Torres
- **THEN** se abre el diálogo «Aceptar a Ana Torres», sin motivo, que explica que la postulación pasará a «Aceptada», que no se podrá cambiar y que la persona verá el estado en «Mis postulaciones», con el foco inicial en «Cancelar»; no se envía nada hasta que confirme

#### Scenario: Aceptar confirmado
- **WHEN** la empresa confirma el diálogo de aceptar
- **THEN** la interfaz envía el cambio de estado a `ACCEPTED`, cierra el diálogo, muestra la postulación como «Aceptada» con la respuesta del servidor y muestra el toast «Se aceptó a Ana Torres.»

#### Scenario: No seleccionar con confirmación
- **WHEN** la empresa elige «No seleccionar» y confirma en el diálogo «No seleccionar a Ana Torres»
- **THEN** la interfaz envía el cambio de estado a `REJECTED`, cierra el diálogo, muestra la postulación como «No seleccionada», muestra el toast «Ana Torres quedó como «No seleccionada».» y el botón de confirmar es de tono destructivo

#### Scenario: Cancelar la confirmación
- **WHEN** la empresa cancela o pulsa Escape en cualquiera de los dos diálogos
- **THEN** no se envía nada, no se muestra un toast y la postulación conserva su estado

#### Scenario: Marcar en revisión
- **WHEN** la empresa elige «Marcar en revisión»
- **THEN** la interfaz envía el cambio de estado a `IN_REVIEW` sin abrir un diálogo, muestra la postulación como «En revisión» y el toast «La postulación de Ana Torres quedó en revisión.»

#### Scenario: Falla marcar en revisión
- **WHEN** el servidor rechaza «Marcar en revisión» o no responde
- **THEN** se muestra un toast de error con el mensaje del servidor, o «No se pudo actualizar la postulación.», que no se cierra solo, y la acción vuelve a estar disponible

#### Scenario: El servidor rechaza una confirmación
- **WHEN** el servidor responde un error al aceptar o no seleccionar, por ejemplo porque la postulación ya no admite el cambio
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones y la postulación conserva su estado

#### Scenario: Consultar el teléfono
- **WHEN** la empresa consulta el teléfono de un postulante con el contacto disponible
- **THEN** el teléfono y el enlace de WhatsApp quedan en la tarjeta, que es contenido persistente, sin toast; si la consulta falla se muestra un toast de error

#### Scenario: Error de carga
- **WHEN** falla la carga de las postulaciones
- **THEN** el error se muestra en la pantalla, junto al listado, y no en un toast, y no se muestra «Aún no se han recibido postulaciones.»

#### Scenario: El foco tras una decisión
- **WHEN** la empresa acepta o no selecciona una postulación y desaparecen sus botones
- **THEN** el foco va a la tarjeta de esa postulación o, si no existe, al encabezado de la página
