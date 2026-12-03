# Spec Delta

## MODIFIED Requirements

### Requirement: Panel de moderación de ofertas
La pantalla de moderación de ofertas SHALL listar las ofertas de cualquier estado con un filtro por estado, mostrar por cada una solo las acciones que su estado admite y mostrar el contenido de la oferta para que el moderador pueda juzgarla. Cada acción SHALL ejecutarse en el diálogo de acción y su resultado SHALL informarse con un toast; la pantalla NO SHALL tener un formulario de motivo en la tarjeta ni un mensaje fijo de resultado.

#### Scenario: Vista inicial
- **WHEN** un moderador abre la pantalla de moderación de ofertas
- **THEN** ve las ofertas pendientes de revisión, con el filtro de estado en «Pendientes de revisión», y un mensaje cuando no hay ninguna

#### Scenario: Cambio de filtro
- **WHEN** el moderador elige otro estado en el filtro
- **THEN** la pantalla carga las ofertas de ese estado, conserva el contenido anterior mientras carga y muestra un estado de carga con texto contextual

#### Scenario: Acciones disponibles por estado
- **WHEN** la pantalla muestra una oferta
- **THEN** ofrece aprobar y rechazar si está `PENDING_REVIEW`; ocultar y cerrar si está `ACTIVE` o `INACTIVE`; restaurar y cerrar si está `HIDDEN`; restaurar si está `REJECTED`; y ninguna acción si está `CLOSED` o `WITHDRAWN`

#### Scenario: Contenido de la oferta
- **WHEN** el moderador abre el detalle de una oferta en la pantalla
- **THEN** ve su descripción, sus responsabilidades, el tipo, el autor y, si existe, el motivo de la última decisión

#### Scenario: Motivo y fecha de la decisión
- **WHEN** la pantalla muestra una oferta rechazada, oculta o cerrada
- **THEN** la tarjeta incluye un bloque destacado con la decisión y su fecha («Rechazada el …», «Ocultada el …» o «Cerrada el …», con la fecha de la última actualización de la oferta) y el motivo con su etiqueta propia: «Motivo del rechazo», «Motivo de la ocultación» o «Motivo del cierre»

#### Scenario: Oferta cerrada sin motivo
- **WHEN** la pantalla muestra una oferta cerrada que no tiene motivo
- **THEN** el bloque de la decisión indica «Cerrada por su autor» con la fecha del cierre, porque la moderación siempre registra un motivo

#### Scenario: Color según la decisión
- **WHEN** la tarjeta muestra el bloque de la decisión
- **THEN** usa un tono distinto para el rechazo, la ocultación y el cierre, y la decisión se entiende también sin el color por su texto y su borde lateral

#### Scenario: Estados sin decisión
- **WHEN** la oferta está pendiente de revisión o activa y no tiene motivo
- **THEN** la tarjeta no muestra el bloque de la decisión

#### Scenario: Abrir el diálogo de una acción
- **WHEN** el moderador elige una acción sobre una oferta
- **THEN** se abre el diálogo de acción con el título «<Acción> la oferta «<título>»» (por ejemplo «Rechazar la oferta «Cajero de tienda»»), la consecuencia en una línea, el campo del motivo obligatorio, «Cancelar» y el botón con el nombre de la acción, y la tarjeta no muestra ningún formulario

#### Scenario: Motivo obligatorio
- **WHEN** el moderador confirma el diálogo con el motivo vacío o solo de espacios
- **THEN** no se envía ninguna solicitud y bajo el campo del motivo aparece «Escribe el motivo de la decisión.»

#### Scenario: Aviso al cerrar
- **WHEN** el moderador elige cerrar una oferta
- **THEN** la consecuencia del diálogo advierte que las postulaciones abiertas pasarán a «Oferta cerrada» y que la acción no se puede deshacer, y el botón de confirmar es de tono destructivo

#### Scenario: Acción aplicada
- **WHEN** el servidor confirma la acción
- **THEN** el diálogo se cierra, se muestra un toast con el resultado (por ejemplo «Se rechazó la oferta «Cajero de tienda».»), la tarjeta se actualiza con la oferta devuelta y, si su nuevo estado ya no coincide con el filtro, la oferta sale de la lista

#### Scenario: Acción en curso
- **WHEN** la solicitud de una acción está en curso
- **THEN** el diálogo muestra «Enviando…», sus botones quedan deshabilitados y no se puede cerrar, y los botones de la pantalla quedan deshabilitados

#### Scenario: El servidor rechaza la acción
- **WHEN** el servidor responde un error a la acción, por ejemplo `OFFER_STATE_INVALID` porque otro moderador ya actuó
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones y el motivo escrito, y la oferta conserva el estado que tenía en la lista

### Requirement: Panel de reportes con contexto y acciones
El panel de reportes SHALL mostrar por cada reporte el resumen de su objetivo, un enlace a la oferta en el panel de moderación, el botón para abrir el contacto con el aviso de que queda registrado y las acciones «Resolver» y «Descartar», que se ejecutan en el diálogo de acción. «Resolver» SHALL ofrecer en el diálogo solo las acciones sobre el objetivo que su estado admite.

#### Scenario: Reporte de oferta en el panel
- **WHEN** un moderador abre `/admin/reports` y hay un reporte de una oferta `ACTIVE`
- **THEN** la fila muestra el título, el estado de la oferta y el nombre del autor, y un enlace «Ver oferta» que abre `/admin/offers` con esa oferta y su estado
- **AND** al elegir «Resolver», el diálogo ofrece «Ocultar la oferta» y «Cerrar la oferta», y no «Rechazar»

#### Scenario: Abrir el contacto
- **WHEN** el moderador pulsa «Contactar al autor»
- **THEN** la fila muestra el teléfono y abre el enlace de WhatsApp, e indica que el acceso quedó registrado
- **AND** si la llamada falla, la fila muestra el error junto al botón y el botón vuelve a estar disponible

#### Scenario: Reporte de una cuenta en el panel
- **WHEN** hay un reporte de una cuenta
- **THEN** la fila muestra su nombre y estado, y al elegir «Resolver» el diálogo ofrece «Suspender la cuenta» con fecha de fin opcional (sin fecha es permanente) y no ofrece acciones de oferta

#### Scenario: Resolver con acción en el panel
- **WHEN** el moderador elige «Resolver», elige «Ocultar la oferta» en el diálogo, escribe el motivo y confirma
- **THEN** el reporte sale de la lista de abiertos y se muestra el toast de confirmación
- **AND** si el servidor responde un error como `OFFER_STATE_INVALID`, el diálogo muestra el motivo del error junto a sus botones y el reporte sigue en la lista

#### Scenario: Sin motivo compartido
- **WHEN** el moderador abre `/admin/reports`
- **THEN** la pantalla no muestra ningún campo de motivo fuera de un diálogo

## ADDED Requirements

### Requirement: Resolver y descartar un reporte desde el diálogo
«Resolver» y «Descartar» SHALL abrir el diálogo de acción con el motivo obligatorio, nombrando el reporte y su objetivo, y SHALL informar su resultado con un toast. El motivo escrito para un reporte NO SHALL aplicarse a otro.

#### Scenario: Resolver sin acción sobre el objetivo
- **WHEN** el moderador elige «Resolver» en el reporte de la oferta «Cajero de tienda», deja «Solo resolver», escribe un motivo y confirma
- **THEN** la interfaz envía `PATCH /api/admin/reports/{id}/resolution` con `decision` `RESOLVE`, sin `action` y con el motivo recortado, y al recibir 200 cierra el diálogo, retira el reporte de la lista y muestra el toast «Reporte resuelto.»

#### Scenario: Resolver con acción sobre la oferta
- **WHEN** el moderador elige «Resolver», elige «Ocultar la oferta» en el diálogo, escribe un motivo y confirma
- **THEN** la interfaz envía `decision` `RESOLVE`, `action` `HIDE` y el motivo recortado, y al recibir 200 cierra el diálogo, retira el reporte de la lista y muestra el toast

#### Scenario: Suspender la cuenta al resolver
- **WHEN** el moderador resuelve el reporte de una cuenta con «Suspender la cuenta» y una fecha de fin
- **THEN** el diálogo muestra el campo de la fecha, que se envía como `suspendedUntil` en formato ISO-8601 UTC, y sin fecha se envía nulo

#### Scenario: Acción sobre el objetivo no válida
- **WHEN** el diálogo de resolver tiene «Suspender la cuenta» elegida con una fecha de fin que ya pasó
- **THEN** el botón «Resolver» queda deshabilitado hasta que la fecha sea válida

#### Scenario: Descartar
- **WHEN** el moderador elige «Descartar», escribe un motivo y confirma
- **THEN** la interfaz envía `decision` `DISMISS` sin `action`, y al recibir 200 cierra el diálogo, retira el reporte de la lista y muestra el toast «Reporte descartado.»

#### Scenario: El diálogo nombra el reporte
- **WHEN** se abre el diálogo de un reporte
- **THEN** el título nombra la acción y el objetivo («Resolver el reporte de «Cajero de tienda»», «Descartar el reporte de Ana Torres») y, si el reporte no trae resumen del objetivo, su número

#### Scenario: Motivo vacío
- **WHEN** el moderador confirma con el motivo vacío o solo de espacios
- **THEN** no se envía nada y bajo el campo aparece «Escribe el motivo de la resolución.»

#### Scenario: El motivo no pasa a otro reporte
- **WHEN** el moderador escribe un motivo en el diálogo de un reporte, cancela y abre el diálogo de otro
- **THEN** el campo del motivo está vacío

#### Scenario: El servidor rechaza la resolución
- **WHEN** el servidor responde un error como `OFFER_STATE_INVALID`
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones, el motivo y los campos propios conservados, y el reporte sigue en la lista

### Requirement: Categorías en la interfaz de administración
La pantalla `/admin/categories` SHALL informar con un toast el resultado de crear, renombrar y desactivar una categoría, y SHALL ejecutar renombrar y desactivar en el diálogo de acción. El error de carga del listado SHALL quedarse en la pantalla, separado del resultado de una acción.

#### Scenario: Crear una categoría
- **WHEN** la persona escribe un nombre y pulsa «Crear categoría» y el servidor responde 201
- **THEN** la categoría aparece en la lista ordenada, el campo se vacía y se muestra el toast «Se creó la categoría «<nombre>».»

#### Scenario: Falla la creación
- **WHEN** el servidor rechaza la creación o no responde
- **THEN** el error aparece junto al botón «Crear categoría», el nombre escrito se conserva, el indicador «Creando…» se apaga y la persona puede reintentar

#### Scenario: Renombrar en el diálogo
- **WHEN** la persona elige «Renombrar» en la categoría «Ventas», escribe un nombre nuevo en el campo del diálogo «Renombrar la categoría «Ventas»» y confirma
- **THEN** la interfaz envía el nombre recortado, y al recibir 200 cierra el diálogo, reemplaza la categoría por la de la respuesta y muestra el toast «Se renombró la categoría «<nombre nuevo>».»

#### Scenario: Nombre vacío o sin cambios
- **WHEN** el campo del nombre del diálogo está vacío, solo tiene espacios o es igual al nombre actual
- **THEN** el botón de confirmar queda deshabilitado

#### Scenario: Falla el renombrado
- **WHEN** el servidor rechaza el renombrado
- **THEN** el diálogo sigue abierto con el mensaje junto a sus botones y el nombre escrito, y la categoría no cambia

#### Scenario: Desactivar con confirmación
- **WHEN** la persona elige «Desactivar» en una categoría activa
- **THEN** se abre el diálogo «Desactivar la categoría «<nombre>»» sin campo de motivo, con la consecuencia («Dejará de estar disponible para nuevas ofertas y no se puede reactivar desde aquí.»), el foco en «Cancelar» y el botón «Desactivar» de tono destructivo, y no se envía nada hasta que confirme

#### Scenario: Categoría desactivada
- **WHEN** la persona confirma y el servidor responde 200
- **THEN** el diálogo se cierra, la categoría se muestra «Inactiva», sin los botones de desactivar, y se muestra el toast «Se desactivó la categoría «<nombre>».»

#### Scenario: Error de carga del listado
- **WHEN** falla la carga de las categorías
- **THEN** el error se muestra en la pantalla junto al listado, con la opción de reintentar, y no en un toast, y no se mezcla con el resultado de ninguna acción

#### Scenario: Sin ventana del navegador
- **WHEN** la persona renombra o desactiva una categoría
- **THEN** la interfaz no usa `window.prompt` ni `window.confirm`
