# Spec Delta

## ADDED Requirements

### Requirement: Listado administrativo de ofertas por estado
El sistema SHALL ofrecer a moderadores y administradores `GET /admin/offers`, que lista las ofertas de cualquier estado, paginadas, filtradas por el parámetro `status` y, sin él, las pendientes de revisión.

#### Scenario: Cola por defecto
- **WHEN** un moderador envía `GET /admin/offers` sin `status`
- **THEN** responde 200 con el sobre `ApiResponse` completo y en `data.content` solo ofertas `PENDING_REVIEW`, de la más antigua a la más reciente con `id` como desempate, dentro de `{ content, page: { size, number, totalElements, totalPages } }`

#### Scenario: Filtro por estado
- **WHEN** un administrador envía `GET /admin/offers?status=ACTIVE`
- **THEN** responde 200 con el sobre `ApiResponse` completo y en `data.content` solo ofertas `ACTIVE`, con los mismos datos que ve su titular, incluidos el estado y el motivo de la última decisión

#### Scenario: Estado sin ofertas
- **WHEN** un moderador consulta un estado en el que no hay ofertas
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data.content` vacío

#### Scenario: Orden permitido
- **WHEN** un moderador envía `GET /admin/offers?status=ACTIVE&sort=createdAt,desc`
- **THEN** responde 200 con las ofertas de la más reciente a la más antigua; las propiedades ordenables son `createdAt`, `updatedAt` e `id`

#### Scenario: Estado desconocido
- **WHEN** un moderador envía `GET /admin/offers?status=ZZZ`
- **THEN** responde 400 con `code` `INVALID_PARAMETER`, `data` null y `details` con `{ field: "status", code, msg }`

#### Scenario: Orden o paginación inválidos
- **WHEN** un moderador envía `GET /admin/offers` con un `sort` fuera de la lista permitida o con `page` o `size` inválidos
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Listado sin sesión
- **WHEN** se envía `GET /admin/offers` sin sesión válida
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

#### Scenario: Listado sin permiso administrativo
- **WHEN** una cuenta sin rol `MODERATOR` ni `ADMIN` envía `GET /admin/offers`
- **THEN** responde 403 con `code` `ACCESS_DENIED` y `data` null

### Requirement: Acciones de moderación sobre ofertas según su estado
El sistema SHALL permitir a moderadores y administradores ocultar, restaurar y cerrar ofertas mediante `PATCH /admin/offers/{offerId}/moderation?action=` con un motivo obligatorio, y SHALL rechazar toda acción que el estado actual de la oferta no admita sin modificar nada.

#### Scenario: Ocultar una oferta activa
- **WHEN** un moderador envía `PATCH /admin/offers/{offerId}/moderation?action=HIDE` con un motivo sobre una oferta `ACTIVE`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con la oferta en `HIDDEN` y el motivo, la oferta deja de ser pública, y el historial de moderación registra al actor, la acción y el motivo

#### Scenario: Restaurar una oferta oculta o rechazada
- **WHEN** un moderador envía `PATCH /admin/offers/{offerId}/moderation?action=RESTORE` con un motivo sobre una oferta `HIDDEN` o `REJECTED`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con la oferta en `ACTIVE`, que vuelve a ser pública

#### Scenario: Cerrar una oferta activa u oculta
- **WHEN** un moderador envía `PATCH /admin/offers/{offerId}/moderation?action=CLOSE` con un motivo sobre una oferta `ACTIVE` u `HIDDEN`
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con la oferta en `CLOSED`, y sus postulaciones abiertas pasan a `CLOSED` en la misma operación

#### Scenario: El autor recibe un aviso
- **WHEN** un moderador oculta, restaura o cierra una oferta
- **THEN** el autor recibe un aviso de moderación con la acción y el motivo

#### Scenario: Acción que el estado no admite
- **WHEN** un moderador envía una acción que el estado actual de la oferta no admite, por ejemplo `HIDE` sobre una oferta `CLOSED`, `RESTORE` sobre una `ACTIVE` o `APPROVE` sobre una que no está pendiente
- **THEN** responde 409 con `code` `OFFER_STATE_INVALID` y `data` null, y la oferta y sus postulaciones no cambian

#### Scenario: Motivo ausente
- **WHEN** un moderador envía la acción sin motivo o con un motivo vacío
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field: "reason", code, msg }`, y la oferta no cambia

#### Scenario: Acción desconocida
- **WHEN** un moderador envía `action=ZZZ`
- **THEN** responde 400 con `code` `INVALID_PARAMETER`, `data` null y `details` con `{ field: "action", code, msg }`

#### Scenario: Oferta inexistente
- **WHEN** un moderador envía una acción sobre una oferta que no existe
- **THEN** responde 404 con `code` `OFFER_NOT_FOUND` y `data` null

#### Scenario: Acción sin sesión o sin permiso
- **WHEN** se envía la acción sin sesión válida, o con una cuenta sin rol `MODERATOR` ni `ADMIN`
- **THEN** responde 401 con `code` `UNAUTHENTICATED` en el primer caso y 403 con `code` `ACCESS_DENIED` en el segundo, ambos con `data` null y sin modificar la oferta

### Requirement: Panel de moderación de ofertas
La pantalla de moderación de ofertas SHALL listar las ofertas de cualquier estado con un filtro por estado, mostrar por cada una solo las acciones que su estado admite y mostrar el contenido de la oferta para que el moderador pueda juzgarla.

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

#### Scenario: Motivo obligatorio
- **WHEN** el moderador elige una acción
- **THEN** la tarjeta de la oferta muestra un formulario con el motivo y los botones de confirmar y cancelar; confirmar sin motivo no envía ninguna solicitud y muestra el mensaje «Escribe el motivo de la decisión.»

#### Scenario: Aviso al cerrar
- **WHEN** el moderador elige cerrar una oferta
- **THEN** el formulario advierte que las postulaciones abiertas pasarán a «Oferta cerrada»

#### Scenario: Acción aplicada
- **WHEN** el servidor confirma la acción
- **THEN** la tarjeta se actualiza con la oferta devuelta y, si su nuevo estado ya no coincide con el filtro, la oferta sale de la lista

#### Scenario: Acción en curso
- **WHEN** la solicitud de una acción está en curso
- **THEN** los botones de la pantalla quedan deshabilitados y la tarjeta muestra un estado de carga con texto contextual

#### Scenario: El servidor rechaza la acción
- **WHEN** el servidor responde un error a la acción, por ejemplo `OFFER_STATE_INVALID` porque otro moderador ya actuó
- **THEN** la pantalla muestra el mensaje del servidor sin bloquearse y la oferta conserva el estado que tenía en la lista

### Requirement: Enlace de moderación desde el detalle de la oferta
El detalle público de una oferta SHALL mostrar un enlace «Moderar» solo a cuentas con rol `MODERATOR` o `ADMIN`, que abre esa oferta en la pantalla de moderación.

#### Scenario: Moderador abre una oferta
- **WHEN** un moderador o administrador abre el detalle de una oferta activa
- **THEN** ve el enlace «Moderar», que abre la pantalla de moderación con el filtro en «Activas» mostrando solo esa oferta y un aviso con la opción «Ver todas las ofertas activas»

#### Scenario: Ver todas
- **WHEN** el moderador activa «Ver todas las ofertas activas»
- **THEN** la pantalla muestra todas las ofertas del filtro y deja de enfocar la oferta

#### Scenario: Visitante o cuenta común
- **WHEN** un visitante o una cuenta sin rol `MODERATOR` ni `ADMIN` abre el detalle de una oferta
- **THEN** no ve el enlace «Moderar»

#### Scenario: Parámetros inválidos en el enlace
- **WHEN** la pantalla de moderación recibe un estado desconocido o un identificador de oferta no numérico
- **THEN** ignora el parámetro inválido y muestra la vista inicial
