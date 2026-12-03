# job-offers Specification

## Purpose

Define la publicación y consulta de ofertas de trabajo y servicios, incluyendo sus estados, categorías y los datos visibles para cada tipo de usuario.

## Requirements

### Requirement: Creación de oferta
El sistema SHALL permitir crear ofertas a cuentas con perfil completo, teléfono verificado, términos aceptados y sin suspensión. Además, las ofertas de tipo `JOB` SHALL requerir que la cuenta tenga el rol `EMPLOYER` vigente; las de tipo `SERVICE` solo requieren los requisitos generales.

#### Scenario: Cuenta habilitada publica
- **WHEN** una cuenta activa, con perfil completo, teléfono verificado y términos aceptados envía `POST /offers` con `type` `SERVICE` y datos válidos
- **THEN** responde 201 con el sobre `ApiResponse` completo (`data` con la oferta asociada a su autor, `code` OK, `msg`, `details` vacío, `timestamp` y `path`) y la oferta queda sujeta a las reglas de revisión

#### Scenario: Empresa verificada publica un empleo
- **WHEN** una cuenta con rol `EMPLOYER` vigente y los requisitos generales envía `POST /offers` con `type` `JOB` y datos válidos
- **THEN** responde 201 con el sobre `ApiResponse` completo y la oferta registrada asociada a su autor

#### Scenario: Cuenta sin empresa verificada publica un empleo
- **WHEN** una cuenta sin rol `EMPLOYER` envía `POST /offers` con `type` `JOB`
- **THEN** responde 403 con `code` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`, `data` null y un `msg` que invita a verificar la empresa con NIT o RUT, y no crea la oferta

#### Scenario: Cuenta no habilitada publica
- **WHEN** una cuenta incompleta, no verificada o suspendida envía `POST /offers`, de cualquier tipo
- **THEN** responde 403 con `code` `ACCOUNT_NOT_ELIGIBLE_TO_PUBLISH` y `data` null, y no crea la oferta

#### Scenario: Publicación sin sesión
- **WHEN** se envía `POST /offers` sin sesión válida
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

#### Scenario: Cuerpo inválido
- **WHEN** un autor habilitado envía `POST /offers` con campos obligatorios ausentes o un `type` desconocido
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field, code, msg }`

### Requirement: Datos de oferta
El sistema SHALL permitir registrar tipo de publicación, título o cargo, descripción, responsabilidades o servicios ofrecidos, categoría, municipio, contacto del autor, fecha y estado; rango salarial, dirección y, en las ofertas de empleo, un correo empresarial de contacto serán opcionales.

#### Scenario: Oferta válida
- **WHEN** el autor envía los campos obligatorios y valores permitidos
- **THEN** el sistema crea la oferta con fecha de publicación y estado inicial según las reglas de revisión

#### Scenario: Oferta de empleo con correo empresarial
- **WHEN** una empresa verificada envía `POST /offers` con `type` `JOB` y un `contactEmail` válido
- **THEN** responde 201 con el sobre `ApiResponse` completo y `data` con la oferta, incluido `contactEmail`

#### Scenario: Correo con formato inválido
- **WHEN** se envía `POST /offers` o `PATCH /offers/{offerId}` con un `contactEmail` que no es un correo válido o supera 254 caracteres
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field: "contactEmail", code, msg }`

#### Scenario: Oferta de servicio con correo empresarial
- **WHEN** se envía `POST /offers` o `PATCH /offers/{offerId}` con `type` `SERVICE` y un `contactEmail`
- **THEN** responde 400 con `code` `CONTACT_EMAIL_NOT_ALLOWED` y `data` null, y no crea ni cambia la oferta

### Requirement: Edición y cierre de oferta
El sistema SHALL permitir al autor editar o cerrar su oferta mientras su estado y las reglas de moderación lo permitan. Editar una oferta con `type` `JOB`, o cambiar el tipo de una oferta a `JOB`, SHALL requerir el rol `EMPLOYER` vigente; cerrar una oferta no lo requiere.

#### Scenario: Autor cierra vacante
- **WHEN** el autor cierra una oferta activa
- **THEN** el sistema marca la oferta como cerrada y deja de ofrecerla como vacante activa

#### Scenario: Usuario ajeno intenta editar
- **WHEN** una persona que no es autora envía `PATCH /offers/{id}` sobre una oferta ajena
- **THEN** responde 404 con `code` `OFFER_NOT_FOUND` y `data` null

#### Scenario: Empresa verificada edita su empleo
- **WHEN** el autor con rol `EMPLOYER` vigente envía `PATCH /offers/{id}` sobre su oferta `JOB` editable
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con la oferta actualizada

#### Scenario: Autor sin rol edita un empleo
- **WHEN** el autor sin rol `EMPLOYER` vigente envía `PATCH /offers/{id}` con `type` `JOB`, sea una oferta `JOB` existente o una `SERVICE` cuyo tipo cambia a `JOB`
- **THEN** responde 403 con `code` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` y `data` null, y la oferta no cambia

#### Scenario: Autor sin rol cierra su empleo
- **WHEN** el autor sin rol `EMPLOYER` vigente cierra su oferta `JOB`
- **THEN** el sistema la cierra con el mismo resultado que para una empresa verificada

### Requirement: Ciclo de vida de oferta
El sistema SHALL distinguir revisión pendiente, publicada/activa, inactiva, rechazada, retirada y cerrada, y SHALL aplicar transiciones permitidas según autoría y permisos de moderación.

#### Scenario: Primera publicación requiere aprobación
- **WHEN** una publicación queda sujeta a revisión
- **THEN** el sistema la mantiene no visible como oferta pública hasta que sea aprobada

#### Scenario: Oferta rechazada
- **WHEN** un moderador rechaza una oferta
- **THEN** el sistema conserva el motivo y no la muestra en los resultados públicos

### Requirement: Consulta y búsqueda de ofertas
El sistema SHALL permitir consultar ofertas publicadas y filtrar o buscar por texto, categoría, tipo y ubicación, con resultados paginados.

#### Scenario: Búsqueda pública
- **WHEN** una persona busca ofertas
- **THEN** el sistema devuelve solo publicaciones visibles y activas que coinciden con los criterios

### Requirement: Privacidad de datos de oferta
El sistema SHALL ocultar dirección exacta y datos de contacto no públicos a visitantes y SHALL evitar exponer datos sensibles del autor en listados públicos.

#### Scenario: Visitante consulta una oferta
- **WHEN** una persona no autenticada consulta una oferta
- **THEN** el sistema devuelve información pública sin teléfono ni dirección exacta privados

### Requirement: Categorías de oferta
Toda oferta SHALL pertenecer a una categoría activa y el sistema SHALL permitir consultar las categorías disponibles.

#### Scenario: Categoría desactivada
- **WHEN** se desactiva una categoría
- **THEN** no puede asignarse a nuevas ofertas y las ofertas existentes conservan su referencia histórica

### Requirement: Tipo de oferta en el formulario de publicación
El formulario de publicación SHALL ofrecer el tipo `JOB` solo a cuentas con rol `EMPLOYER` vigente, según los roles de `GET /me`.

#### Scenario: Empresa verificada elige tipo
- **WHEN** una cuenta con rol `EMPLOYER` abre el formulario
- **THEN** puede elegir entre Empleo y Servicio

#### Scenario: Cuenta sin empresa verificada
- **WHEN** una cuenta sin rol `EMPLOYER` abre el formulario
- **THEN** solo puede publicar Servicio y ve un acceso "Verificar mi empresa" que lleva a la verificación de empresa

#### Scenario: Rechazo del backend
- **WHEN** el backend responde `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`
- **THEN** el formulario muestra el mensaje y el acceso "Verificar mi empresa"

### Requirement: Correo empresarial en la consulta de ofertas
El sistema SHALL incluir `contactEmail` (nulo si no existe) en las respuestas de consulta pública y propia de ofertas.

#### Scenario: Detalle público
- **WHEN** un visitante envía `GET /offers/{offerId}` de una oferta activa con correo empresarial
- **THEN** responde 200 con el sobre `ApiResponse` completo y `data` con `contactEmail`

#### Scenario: Listados
- **WHEN** se consulta `GET /offers` o `GET /offers/mine`
- **THEN** cada elemento de `data.content` incluye `contactEmail`, nulo si la oferta no lo tiene

### Requirement: Contacto del autor de una oferta de servicio
El sistema SHALL ofrecer `GET /offers/{offerId}/contact`, que devuelve el teléfono del autor y su enlace de WhatsApp solo a una cuenta autenticada, activa y con teléfono verificado, y solo para ofertas `SERVICE` en estado activo cuyo autor tenga la cuenta activa.

#### Scenario: Cuenta verificada consulta el contacto
- **WHEN** una cuenta activa con teléfono verificado envía `GET /offers/{offerId}/contact` de una oferta `SERVICE` activa que no es suya
- **THEN** responde 200 con el sobre `ApiResponse` completo (`code` OK, `msg`, `details` vacío, `timestamp` y `path`) y `data` `{ phone, whatsappUrl }` con el teléfono del autor y su enlace de WhatsApp

#### Scenario: Visitante sin sesión
- **WHEN** se envía `GET /offers/{offerId}/contact` sin sesión válida
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null, sin teléfono ni enlace

#### Scenario: Cuenta sin teléfono verificado o no activa
- **WHEN** una cuenta autenticada sin teléfono verificado, suspendida o no activa envía `GET /offers/{offerId}/contact`
- **THEN** responde 403 con `code` `VERIFIED_ACCOUNT_REQUIRED` y `data` null, sin teléfono ni enlace

#### Scenario: Oferta inexistente, no activa o de autor no activo
- **WHEN** una cuenta verificada envía `GET /offers/{offerId}/contact` de una oferta que no existe, que no está activa o cuyo autor no tiene la cuenta activa
- **THEN** responde 404 con `code` `OFFER_NOT_FOUND` y `data` null

#### Scenario: Oferta de empleo
- **WHEN** una cuenta verificada envía `GET /offers/{offerId}/contact` de una oferta `JOB` activa
- **THEN** responde 409 con `code` `OFFER_CONTACT_NOT_AVAILABLE` y `data` null, y el contacto de la empresa sigue entregándose solo por la postulación

#### Scenario: Autor consulta su propia oferta
- **WHEN** el autor envía `GET /offers/{offerId}/contact` de su propia oferta `SERVICE`
- **THEN** responde 409 con `code` `CANNOT_CONTACT_OWN_OFFER` y `data` null, y la consulta no se registra ni cuenta para el límite

#### Scenario: Identificador inválido
- **WHEN** se envía `GET /offers/abc/contact`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

### Requirement: Contacto de servicio fuera de las respuestas públicas
El sistema SHALL NOT incluir el teléfono ni el enlace de WhatsApp del autor de una oferta `SERVICE` en `GET /offers`, `GET /offers/{offerId}` ni en ninguna otra respuesta pública; solo se entrega por `GET /offers/{offerId}/contact`.

#### Scenario: Detalle y listados públicos de un servicio
- **WHEN** cualquier persona consulta `GET /offers` o `GET /offers/{offerId}` con una oferta `SERVICE` activa
- **THEN** la respuesta no incluye teléfono ni enlace de WhatsApp del autor

### Requirement: Contacto del servicio en el detalle de la oferta
El detalle de una oferta `SERVICE` SHALL mostrar a la persona autenticada una acción «Ver contacto» que consulta el contacto solo al activarla, y a la persona sin sesión el mensaje «Inicia sesión y verifica tu cuenta para ver el contacto» con acceso al inicio de sesión.

#### Scenario: Persona verificada ve el contacto
- **WHEN** una persona autenticada activa «Ver contacto» y el backend responde con el contacto
- **THEN** el detalle muestra el teléfono y un enlace «Contactar por WhatsApp» que abre `whatsappUrl` en una pestaña nueva con `rel="noopener noreferrer"`

#### Scenario: Visitante sin sesión
- **WHEN** una persona sin sesión abre el detalle de una oferta `SERVICE`
- **THEN** ve el mensaje «Inicia sesión y verifica tu cuenta para ver el contacto» con el enlace al inicio de sesión, sin el aviso «Inicia sesión para postularte» de las ofertas de empleo, y no se hace ninguna consulta de contacto

#### Scenario: Rechazo del backend
- **WHEN** el backend responde `VERIFIED_ACCOUNT_REQUIRED`, `CANNOT_CONTACT_OWN_OFFER` o `CONTACT_REVEAL_LIMIT`
- **THEN** el detalle muestra el mensaje del error y no muestra teléfono ni enlace

#### Scenario: Oferta de empleo
- **WHEN** una persona abre el detalle de una oferta `JOB`
- **THEN** el detalle no muestra la acción «Ver contacto»

### Requirement: Contrato del cierre de oferta
El sistema SHALL ofrecer `POST /offers/{offerId}/close`, que cierra una oferta activa del autor y devuelve la oferta cerrada, y SHALL rechazar el cierre de toda oferta que no sea activa.

#### Scenario: Autor cierra su oferta activa
- **WHEN** el autor envía `POST /offers/{offerId}/close` de su oferta activa
- **THEN** responde 200 con el sobre `ApiResponse` completo (`data` con la oferta en estado `CLOSED`, `code` OK, `msg`, `details` vacío, `timestamp` y `path`) y la oferta deja de ser pública

#### Scenario: Oferta que no está activa
- **WHEN** el autor envía `POST /offers/{offerId}/close` de una oferta pendiente de revisión, inactiva, rechazada, oculta o ya cerrada
- **THEN** responde 409 con `code` `OFFER_STATE_INVALID` y `data` null, y la oferta y sus postulaciones no cambian

#### Scenario: Oferta ajena o inexistente
- **WHEN** una persona envía `POST /offers/{offerId}/close` de una oferta que no es suya o que no existe
- **THEN** responde 404 con `code` `OFFER_NOT_FOUND` y `data` null

#### Scenario: Cierre sin sesión
- **WHEN** se envía `POST /offers/{offerId}/close` sin sesión válida
- **THEN** responde 401 con `code` `UNAUTHENTICATED` y `data` null

#### Scenario: Identificador inválido
- **WHEN** el `offerId` no es numérico
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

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

### Requirement: Postulaciones de una oferta cerrada en la interfaz
La página «Mis ofertas» SHALL seguir ofreciendo al autor el acceso a las postulaciones de una oferta mientras esté activa o cerrada.

#### Scenario: Oferta cerrada con postulaciones
- **WHEN** el autor ve una oferta cerrada
- **THEN** conserva el enlace «Postulaciones», que lleva a las postulaciones de esa oferta

### Requirement: Filtros de la lista de ofertas desde la dirección
La interfaz SHALL aplicar a la lista de ofertas (`/offers`) los filtros `q` y `categoryId` recibidos en la dirección, mostrarlos en el formulario de filtros y consultar `GET /api/offers` con ellos al abrir la pantalla. Un valor ausente o inválido SHALL ignorarse sin mostrar un error.

#### Scenario: Palabras clave en la dirección
- **WHEN** una persona abre `/offers?q=cocina`
- **THEN** el campo «Palabras clave» muestra `cocina` y la lista se consulta con `q=cocina`

#### Scenario: Categoría en la dirección
- **WHEN** una persona abre `/offers?categoryId=3` y existe la categoría 3
- **THEN** el selector de categoría muestra esa categoría y la lista se consulta con `categoryId=3`

#### Scenario: Categoría inexistente o valor inválido
- **WHEN** la dirección trae un `categoryId` que no es numérico o que no existe en las categorías
- **THEN** la interfaz ignora ese filtro, consulta la lista sin él y no muestra un error

#### Scenario: Sin filtros en la dirección
- **WHEN** una persona abre `/offers` sin parámetros
- **THEN** la lista se consulta sin filtros, como hasta ahora

### Requirement: Reintento tras un error en el formulario de publicación
El formulario de publicación y edición de ofertas SHALL volver a permitir el envío cuando una solicitud de guardado termina con error, y SHALL dejar de mostrar el estado de carga cuando falla la carga de la oferta que se edita.

#### Scenario: El servidor rechaza el guardado
- **WHEN** la persona envía el formulario y el servidor responde un error, por ejemplo `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` o un fallo de red
- **THEN** la página muestra el error, el botón de envío vuelve a su texto normal y queda habilitado en cuanto el formulario sea válido, y la persona puede corregir y enviar de nuevo sin recargar la página

#### Scenario: Guardado en curso
- **WHEN** la solicitud de guardado está en curso
- **THEN** el botón de envío queda deshabilitado y muestra «Guardando…»

#### Scenario: Falla la carga de la oferta que se edita
- **WHEN** la persona abre la edición de una oferta y la consulta de sus ofertas falla
- **THEN** desaparece «Cargando formulario…» y la página muestra el error de carga

### Requirement: Validación del rango salarial en el formulario de publicación
El formulario de publicación y edición de ofertas SHALL rechazar, antes de enviar, un salario mínimo mayor que el salario máximo, con el mensaje «El salario mínimo no puede superar al máximo.» debajo de los campos de salario.

#### Scenario: Mínimo mayor que el máximo
- **WHEN** la persona escribe un salario mínimo mayor que el máximo
- **THEN** se muestra «El salario mínimo no puede superar al máximo.» debajo de los campos de salario, el botón de envío queda deshabilitado y no se envía ninguna solicitud

#### Scenario: La persona corrige el rango
- **WHEN** la persona corrige el salario para que el mínimo sea menor o igual que el máximo
- **THEN** desaparece el mensaje del rango y el botón de envío vuelve a habilitarse si el resto del formulario es válido

#### Scenario: Solo uno de los dos salarios
- **WHEN** la persona deja vacío el salario mínimo o el máximo
- **THEN** el rango no se valida y el formulario puede enviarse

#### Scenario: El servidor rechaza el rango
- **WHEN** el servidor responde `400 SALARY_RANGE_INVALID`
- **THEN** su mensaje se muestra debajo de los campos de salario, no como error general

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
La pantalla de publicación y edición de ofertas (`/publish-offer` y `/offers/edit/{offerId}`) NO SHALL listar las ofertas propias, y tras un guardado exitoso SHALL ofrecer el enlace «Ver mis ofertas», que abre `/my-offers`, como enlace persistente de la pantalla porque el toast del resultado no lleva enlaces.

#### Scenario: Abrir el formulario de publicación
- **WHEN** una persona con ofertas abre `/publish-offer`
- **THEN** la pantalla muestra solo el formulario, sin la lista de sus ofertas, y no consulta `GET /offers/mine`

#### Scenario: Guardado exitoso
- **WHEN** el servidor acepta la oferta publicada o editada
- **THEN** se muestra el toast de éxito y la pantalla ofrece el enlace «Ver mis ofertas», que abre `/my-offers`, y no lo muestra antes del primer guardado exitoso

### Requirement: Identificador del autor en la consulta pública de ofertas
El sistema SHALL incluir `authorId` (numérico) en cada oferta de las consultas públicas `GET /offers` y `GET /offers/{offerId}`, para que la interfaz pueda reportar al autor y no ofrecerle reportarse a sí mismo. La respuesta SHALL NOT incluir su teléfono ni su dirección.

#### Scenario: Detalle público con el autor
- **WHEN** un visitante envía `GET /offers/{offerId}` de una oferta activa
- **THEN** responde `200` con el sobre `ApiResponse` completo (`data`, `code` `OK`, `msg`, `details` vacío, `timestamp` y `path`)
- **AND** `data` incluye `authorId` numérico, igual al `authorId` que la propia persona autora ve en `GET /offers/mine`, y no incluye teléfono ni dirección

#### Scenario: Listado público con el autor
- **WHEN** se consulta `GET /offers`
- **THEN** cada elemento de `data.content` incluye `authorId` numérico, dentro de la página `{ content, page: { size, number, totalElements, totalPages } }` con el mismo orden y la misma lista blanca de `sort`

#### Scenario: Oferta que no es pública
- **WHEN** un visitante envía `GET /offers/{offerId}` de una oferta inexistente o que no está activa
- **THEN** responde `404` con `code` `OFFER_NOT_FOUND` y `data` nulo, sin revelar al autor

#### Scenario: Parámetros inválidos del listado
- **WHEN** se consulta `GET /offers` con un `sort`, una página o un tamaño inválidos
- **THEN** responde `400` con `code` `INVALID_PARAMETER` y `data` nulo

### Requirement: Indicador de oferta reportada en las respuestas de ofertas
Las respuestas de ofertas que ve su autor o un moderador SHALL incluir `reportedForReview` (booleano): verdadero mientras la oferta está en revisión por reportes y falso en cualquier otro caso. El motivo de revisión (`reviewReason`) SHALL explicar que está en revisión por reportes, sin identificar a quienes reportaron.

#### Scenario: El autor ve que su oferta está en revisión por reportes
- **WHEN** el autor envía `GET /offers/mine` de una oferta que alcanzó el umbral
- **THEN** responde `200` con el sobre `ApiResponse` completo y la página `{ content, page: { size, number, totalElements, totalPages } }`
- **AND** el elemento tiene `status` `PENDING_REVIEW`, `reportedForReview` verdadero y un `reviewReason` que menciona los reportes y no incluye identidades ni explicaciones de quienes reportaron

#### Scenario: Listado administrativo
- **WHEN** un moderador envía `GET /admin/offers?status=PENDING_REVIEW`
- **THEN** cada elemento incluye `reportedForReview`, verdadero solo en las enviadas por reportes, con el mismo orden por defecto y la misma lista blanca de `sort`

#### Scenario: La marca se limpia al decidir
- **WHEN** un moderador aprueba, rechaza, oculta, restaura o cierra la oferta
- **THEN** `reportedForReview` pasa a falso y `reviewReason` conserva solo el motivo de la decisión, si la decisión lleva uno

#### Scenario: Oferta nueva o editada
- **WHEN** una oferta pasa a `PENDING_REVIEW` por ser nueva o por una edición de su autor
- **THEN** `reportedForReview` es falso

#### Scenario: Sin sesión o sin permiso
- **WHEN** se envía `GET /admin/offers` sin sesión válida o con una cuenta sin rol `MODERATOR` ni `ADMIN`
- **THEN** responde `401` con `code` `UNAUTHENTICATED` o `403` con `code` `ACCESS_DENIED`, con `data` nulo

### Requirement: Una oferta en revisión por reportes no es pública
Una oferta enviada a revisión por reportes SHALL comportarse como cualquier oferta `PENDING_REVIEW`: no aparece en las consultas públicas ni admite postulaciones nuevas, y su autor puede seguir editándola sin que eso cambie su estado.

#### Scenario: Consulta pública
- **WHEN** un visitante envía `GET /offers/{offerId}` de una oferta en revisión por reportes
- **THEN** responde `404` con `code` `OFFER_NOT_FOUND` y `data` nulo, sin revelar a su autor

#### Scenario: Postulación a una oferta en revisión
- **WHEN** una cuenta elegible envía `POST /applications` sobre una oferta en revisión por reportes
- **THEN** responde `409` con `code` `OFFER_NOT_AVAILABLE` y `data` nulo

#### Scenario: Edición del autor
- **WHEN** el autor edita una oferta en revisión por reportes
- **THEN** la oferta sigue `PENDING_REVIEW` y reportada, y los reportes abiertos siguen abiertos

### Requirement: Ofertas de empleo de una empresa revocada
El sistema SHALL pasar a `INACTIVE`, en la misma operación en que se revoca la verificación de una empresa, todas las ofertas `JOB` en `ACTIVE` de esa cuenta, con el motivo de la revocación como motivo de la oferta. Una oferta `INACTIVE` NO SHALL ser pública ni recibir postulaciones. El sistema NO SHALL tocar las ofertas de servicio (`SERVICE`) ni las que no estén `ACTIVE`.

#### Scenario: Se inactivan las ofertas de empleo activas
- **WHEN** se revoca la verificación de una empresa con ofertas `JOB` activas
- **THEN** cada una pasa a `INACTIVE` con el motivo de la revocación en `reviewReason`, deja de aparecer en `GET /offers` y su detalle responde 404 `OFFER_NOT_FOUND`

#### Scenario: Ofertas que no cambian
- **WHEN** la empresa también tiene una oferta `SERVICE` activa, una oferta `JOB` en `PENDING_REVIEW`, `HIDDEN` o `CLOSED`
- **THEN** esas ofertas conservan su estado

#### Scenario: No se admiten postulaciones
- **WHEN** una persona intenta postularse a una oferta `INACTIVE`
- **THEN** responde 409 con `code` `OFFER_NOT_AVAILABLE` y `data` null

#### Scenario: La autora ve el motivo
- **WHEN** la empresa abre «Mis ofertas» tras la revocación
- **THEN** cada oferta inactivada muestra su estado y el motivo

#### Scenario: Las postulaciones abiertas se conservan
- **WHEN** una oferta tenía postulaciones `SUBMITTED` o `IN_REVIEW` al inactivarse
- **THEN** conservan su estado

#### Scenario: Revocación sin ofertas activas
- **WHEN** la empresa no tiene ofertas `JOB` activas
- **THEN** la revocación se completa sin cambios en ofertas

### Requirement: Recuperar una oferta inactivada tras reverificarse
El sistema SHALL permitir a la autora editar una oferta `JOB` `INACTIVE` solo mientras tenga el rol `EMPLOYER`, y al guardarla SHALL pasarla a `PENDING_REVIEW` para que moderación la apruebe.

#### Scenario: Editar sin estar verificada
- **WHEN** la empresa revocada intenta editar una oferta `JOB` `INACTIVE`
- **THEN** responde 403 con `code` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` y `data` null, y la oferta no cambia

#### Scenario: Editar después de reverificarse
- **WHEN** la empresa, de nuevo verificada, guarda una oferta `JOB` `INACTIVE`
- **THEN** responde 200 con la oferta en `PENDING_REVIEW`, y deja de ser privada solo cuando moderación la aprueba
