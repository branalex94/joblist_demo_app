# job-seeker-profiles Specification

## Purpose

Permite a las personas indicar que buscan empleo, describir su experiencia y disponibilidad, y controlar su exposición ante quienes buscan trabajadores.

## Requirements

### Requirement: Creación y edición de perfil laboral
El sistema SHALL permitir que una persona autenticada cree y actualice su perfil laboral con habilidades, experiencia, disponibilidad y descripción personal.

#### Scenario: Perfil laboral válido
- **WHEN** una persona guarda información laboral válida
- **THEN** el sistema asocia el perfil a su cuenta y confirma su disponibilidad actual

### Requirement: Activación de búsqueda laboral
El sistema SHALL permitir al titular activar o desactivar su disponibilidad para trabajar.

#### Scenario: Persona desactiva búsqueda
- **WHEN** la persona desactiva su disponibilidad
- **THEN** el perfil deja de aparecer en consultas de personas disponibles

### Requirement: Consulta autorizada de perfiles laborales
El sistema SHALL limitar la búsqueda de perfiles laborales a usuarios autenticados y SHALL devolver solo la información que el titular haya autorizado para mostrar.

#### Scenario: Usuario autenticado busca trabajadores
- **WHEN** consulta perfiles disponibles
- **THEN** recibe perfiles activos sin teléfono, documento, dirección exacta ni datos usados para verificar identidad

#### Scenario: Visitante consulta perfiles
- **WHEN** una persona sin sesión válida consulta `GET /api/profiles`
- **THEN** la respuesta es 401 con `data` `null`, `code` `UNAUTHENTICATED`, `details` vacío y el mismo sobre de error que cualquier otro 401

#### Scenario: Búsqueda sin texto
- **WHEN** un usuario autenticado consulta `GET /api/profiles` sin el parámetro `q`
- **THEN** la respuesta es 200 con `code` `OK`, un `msg` descriptivo, `details` vacío, `timestamp` y `path`, y en `data` una página `{ content, page: { size, number, totalElements, totalPages } }` con los perfiles disponibles y visibles, del actualizado más recientemente al más antiguo, y nunca un 500

#### Scenario: Búsqueda con texto vacío o en blanco
- **WHEN** un usuario autenticado consulta `GET /api/profiles` con `q` vacío o formado solo por espacios
- **THEN** la respuesta es idéntica a la de una búsqueda sin el parámetro `q`

#### Scenario: Búsqueda con texto
- **WHEN** un usuario autenticado consulta `GET /api/profiles` con `q`, sin importar mayúsculas o minúsculas
- **THEN** la respuesta es 200 con el sobre de éxito y en `data.content` solo los perfiles disponibles y visibles cuyas habilidades o experiencia contienen el texto

#### Scenario: Búsqueda sin coincidencias
- **WHEN** un usuario autenticado consulta `GET /api/profiles` con un texto que ningún perfil disponible y visible contiene
- **THEN** la respuesta es 200 con el sobre de éxito, `data.content` igual a `[]` y `data.page.totalElements` igual a 0

#### Scenario: Perfiles no disponibles o no visibles
- **WHEN** un usuario autenticado consulta `GET /api/profiles` con o sin `q`
- **THEN** los perfiles desactivados o no visibles no aparecen en `data.content`

#### Scenario: Orden solicitado
- **WHEN** un usuario autenticado consulta `GET /api/profiles?sort=updatedAt,asc`
- **THEN** la respuesta es 200 con el sobre de éxito y los perfiles en `data.content` del actualizado más antiguamente al más reciente, con `id` como desempate y sin repetir elementos entre páginas

#### Scenario: Orden o paginación inválidos
- **WHEN** un usuario autenticado consulta `GET /api/profiles` con un `sort` distinto de `updatedAt` o con una paginación inválida
- **THEN** la respuesta es 400 con `data` `null` y `code` `INVALID_PARAMETER`, nunca 500

### Requirement: Identidad recortada en perfiles públicos
El sistema SHALL mostrar en la búsqueda de perfiles solo el nombre de pila y la inicial del primer apellido de la persona, y nunca su nombre completo.

#### Scenario: Nombre con nombre y apellido
- **WHEN** un usuario autenticado consulta `GET /api/profiles` y un perfil pertenece a «Carlos Martínez Rojas»
- **THEN** la respuesta es 200 con `code` `OK`, `details` vacío, `timestamp` y `path`, y ese elemento de `data.content` trae `fullName` igual a `Carlos M.`

#### Scenario: Nombre de una sola palabra
- **WHEN** un usuario autenticado consulta `GET /api/profiles` y un perfil pertenece a una cuenta cuyo nombre es «Carlos»
- **THEN** el elemento trae `fullName` igual a `Carlos`

#### Scenario: Nombre completo no expuesto
- **WHEN** un usuario autenticado consulta `GET /api/profiles` con cualquier `q` o `sort`
- **THEN** ningún elemento de `data.content` contiene el nombre completo ni más de una inicial de apellido, y tampoco `id` de la cuenta, teléfono, documento ni dirección

### Requirement: Sin contacto desde la búsqueda de perfiles
El sistema SHALL NOT ofrecer ninguna vía de contacto con la persona desde la búsqueda de perfiles; el contacto solo se comparte cuando la persona se postula a una oferta, según `job-applications`.

#### Scenario: Tarjeta sin contacto
- **WHEN** un usuario autenticado abre la página «Buscar trabajadores» y hay resultados
- **THEN** cada tarjeta muestra nombre recortado, habilidades, experiencia, descripción y fecha de actualización, sin teléfono, enlace de WhatsApp ni botón de contacto, y la página indica que el contacto solo se comparte si la persona se postula a una oferta

### Requirement: Página de búsqueda de trabajadores
El sistema SHALL ofrecer a todo usuario autenticado la página «Buscar trabajadores», que consulta `GET /api/profiles` por texto y muestra los resultados paginados.

#### Scenario: Carga inicial
- **WHEN** un usuario autenticado abre la página
- **THEN** la página muestra un estado de carga con texto contextual y, al responder la API con 200, la primera página de perfiles ordenada del actualizado más reciente al más antiguo, con el control de paginación según `data.page`

#### Scenario: Búsqueda por texto
- **WHEN** el usuario escribe un texto y ejecuta la búsqueda
- **THEN** la página envía `q` con ese texto y `page` 0, deshabilita el campo y la acción mientras la solicitud está en curso, conserva los resultados anteriores hasta recibir la respuesta y luego muestra `data.content` de la respuesta 200

#### Scenario: Búsqueda sin texto o en blanco
- **WHEN** el usuario ejecuta la búsqueda con el campo vacío o solo con espacios
- **THEN** la página muestra los perfiles disponibles y visibles, igual que la carga inicial

#### Scenario: Cambio de página
- **WHEN** el usuario elige otra página de resultados
- **THEN** la página solicita esa página con el mismo `q` y el mismo orden, y muestra el nuevo `data.content`

#### Scenario: Orden
- **WHEN** el usuario cambia el orden entre «Más recientes» y «Más antiguos»
- **THEN** la página solicita `sort` igual a `updatedAt,desc` o `updatedAt,asc` desde la página 0

#### Scenario: Sin resultados
- **WHEN** la API responde 200 con `data.content` igual a `[]`
- **THEN** la página muestra un mensaje de que no hay trabajadores que coincidan, sin tratarlo como error

#### Scenario: Error de la solicitud
- **WHEN** la API responde con un error distinto de 401
- **THEN** la página muestra el `msg` del sobre de error, conserva los resultados anteriores y no queda bloqueada

#### Scenario: Sesión no válida
- **WHEN** la API responde 401 con `code` `UNAUTHENTICATED`
- **THEN** la aplicación trata la sesión como no válida según el comportamiento común de autenticación

#### Scenario: Acceso sin sesión
- **WHEN** una persona sin sesión abre la ruta de la página
- **THEN** la aplicación la lleva a iniciar sesión antes de mostrar la búsqueda

### Requirement: Etiquetas estructuradas del perfil laboral
El sistema SHALL exigir que el titular etiquete su perfil con de uno a tres tipos de habilidad, elegidos de una lista cerrada, y SHALL permitir indicar además un rango de años de experiencia, que es opcional. Quien no tiene habilidades que destacar elige `NONE` («Sin habilidades destacadas»), que no se combina con otro tipo.

#### Scenario: Guardar etiquetas válidas
- **WHEN** el titular autenticado envía `PUT /api/profiles/me` con los campos de siempre, `experienceRange` `OVER_FIVE` y `skillTypes` `["CONSTRUCTION","TECHNICAL_TRADES"]`
- **THEN** la respuesta es 200 con `code` `OK`, `details` vacío, `timestamp` y `path`, y `data` con el perfil propio que incluye `experienceRange` `OVER_FIVE` y `skillTypes` con esos dos valores

#### Scenario: Consultar el perfil propio con etiquetas
- **WHEN** el titular consulta `GET /api/profiles/me` después de guardar etiquetas
- **THEN** la respuesta es 200 con el sobre de éxito y `data` con las mismas `experienceRange` y `skillTypes` que devuelve el guardado

#### Scenario: Guardar sin rango de experiencia
- **WHEN** el titular envía `PUT /api/profiles/me` con `skillTypes` `["CONSTRUCTION"]` y sin `experienceRange`, o con `experienceRange` `null`
- **THEN** la respuesta es 200 con el sobre de éxito y `data` con `experienceRange` `null` y `skillTypes` `["CONSTRUCTION"]`

#### Scenario: Guardar sin tipo de habilidad
- **WHEN** el titular envía `PUT /api/profiles/me` sin `skillTypes`, con `skillTypes` `null` o con `skillTypes` `[]`
- **THEN** la respuesta es 400 con `data` `null`, `code` `VALIDATION_FAILED` y `details` con `{ field, code, msg }` donde `field` es `skillTypes`, y el perfil no cambia

#### Scenario: Sin habilidades destacadas
- **WHEN** el titular envía `PUT /api/profiles/me` con `skillTypes` `["NONE"]`
- **THEN** la respuesta es 200 con el sobre de éxito y `data` con `skillTypes` igual a `["NONE"]`

#### Scenario: Sin habilidades destacadas combinado con otro tipo
- **WHEN** el titular envía `PUT /api/profiles/me` con `skillTypes` `["NONE","BEAUTY"]`
- **THEN** la respuesta es 400 con `data` `null`, `code` `VALIDATION_FAILED` y `details` con `field` igual a `skillTypes`, y el perfil no cambia

#### Scenario: Reemplazar etiquetas
- **WHEN** el titular guarda su perfil con `skillTypes` `["BEAUTY"]` teniendo antes `["CONSTRUCTION","SECURITY"]`
- **THEN** `GET /api/profiles/me` devuelve `skillTypes` igual a `["BEAUTY"]`

#### Scenario: Etiqueta desconocida
- **WHEN** el titular envía `PUT /api/profiles/me` con `experienceRange` o algún elemento de `skillTypes` que no pertenece a la lista
- **THEN** la respuesta es 400 con `data` `null` y `code` `MALFORMED_REQUEST` (el mismo que recibe cualquier cuerpo con un valor de enumeración desconocido), y el perfil no cambia

#### Scenario: Demasiados tipos de habilidad
- **WHEN** el titular envía `PUT /api/profiles/me` con más de tres tipos distintos en `skillTypes`
- **THEN** la respuesta es 400 con `data` `null`, `code` `VALIDATION_FAILED` y `details` con `{ field, code, msg }` donde `field` es `skillTypes`, y el perfil no cambia

#### Scenario: Tipos repetidos
- **WHEN** el titular envía `PUT /api/profiles/me` con `skillTypes` `["BEAUTY","BEAUTY"]`
- **THEN** la respuesta es 200 y el perfil guarda `skillTypes` igual a `["BEAUTY"]`

#### Scenario: Perfil sin sesión
- **WHEN** una persona sin sesión válida envía `PUT /api/profiles/me` o consulta `GET /api/profiles/me`
- **THEN** la respuesta es 401 con `data` `null` y `code` `UNAUTHENTICATED`

#### Scenario: Perfiles anteriores sin etiquetas
- **WHEN** existe un perfil creado antes de este cambio y su titular consulta `GET /api/profiles/me`
- **THEN** la respuesta es 200 con `experienceRange` `null` y `skillTypes` `[]`, sin que el sistema le asigne ninguna etiqueta, y su próximo guardado debe incluir al menos un tipo de habilidad

### Requirement: Listas cerradas de etiquetas
El sistema SHALL aceptar como etiquetas solo los valores de estas listas: rangos de experiencia `UNDER_1`, `ONE_TO_THREE`, `THREE_TO_FIVE` y `OVER_FIVE`; tipos de habilidad `FOOD_KITCHEN`, `CONSTRUCTION`, `CUSTOMER_SERVICE_SALES`, `TRANSPORT_DELIVERY`, `TECHNICAL_TRADES`, `CARE_HOME`, `ADMIN_ACCOUNTING`, `BEAUTY`, `SECURITY`, `EDUCATION`, `OTHER` y `NONE`.

#### Scenario: Cada valor de la lista se acepta
- **WHEN** el titular guarda su perfil con cualquiera de los cuatro rangos, o con cualquiera de los once tipos distintos de `NONE`
- **THEN** la respuesta es 200 y `GET /api/profiles/me` devuelve ese mismo valor

#### Scenario: Valor fuera de las listas en una consulta
- **WHEN** un usuario autenticado consulta `GET /api/profiles?skillTypes=NINGUNO`
- **THEN** la respuesta es 400 con `data` `null` y `code` `INVALID_PARAMETER`

### Requirement: Etiquetas en los perfiles públicos
El sistema SHALL incluir `experienceRange` y `skillTypes` en cada perfil que devuelve la búsqueda de perfiles.

#### Scenario: Perfil etiquetado en la búsqueda
- **WHEN** un usuario autenticado consulta `GET /api/profiles` y un perfil disponible y visible tiene etiquetas
- **THEN** la respuesta es 200 con el sobre de éxito y ese elemento de `data.content` trae `experienceRange` y `skillTypes` con sus valores, junto con los campos públicos ya existentes y sin teléfono, documento, dirección ni id de cuenta

#### Scenario: Perfil sin etiquetas en la búsqueda
- **WHEN** un usuario autenticado consulta `GET /api/profiles` sin filtros de etiqueta y un perfil anterior a este cambio no tiene etiquetas
- **THEN** ese elemento aparece en `data.content` con `experienceRange` `null` y `skillTypes` `[]`

### Requirement: Filtros de búsqueda por etiqueta
El sistema SHALL permitir filtrar `GET /api/profiles` por uno o varios rangos de experiencia (`experienceRanges`) y por uno o varios tipos de habilidad (`skillTypes`), combinándolos con «y» entre sí y con `q`.

#### Scenario: Un rango de experiencia
- **WHEN** un usuario autenticado consulta `GET /api/profiles?experienceRanges=OVER_FIVE`
- **THEN** la respuesta es 200 con el sobre de éxito y en `data.content` solo perfiles disponibles y visibles cuyo `experienceRange` es `OVER_FIVE`

#### Scenario: Varios rangos de experiencia
- **WHEN** un usuario autenticado consulta `GET /api/profiles?experienceRanges=THREE_TO_FIVE,OVER_FIVE`
- **THEN** `data.content` contiene los perfiles cuyo `experienceRange` es `THREE_TO_FIVE` o `OVER_FIVE`, y la misma consulta con el parámetro repetido (`experienceRanges=THREE_TO_FIVE&experienceRanges=OVER_FIVE`) da el mismo resultado

#### Scenario: Varios tipos de habilidad
- **WHEN** un usuario autenticado consulta `GET /api/profiles?skillTypes=FOOD_KITCHEN,BEAUTY`
- **THEN** `data.content` contiene los perfiles que tienen al menos uno de esos dos tipos entre sus `skillTypes`, sin repetir un perfil aunque tenga ambos, y `data.page.totalElements` cuenta cada perfil una sola vez

#### Scenario: Filtros combinados
- **WHEN** un usuario autenticado consulta `GET /api/profiles?q=soldadura&skillTypes=CONSTRUCTION&experienceRanges=OVER_FIVE`
- **THEN** `data.content` contiene solo los perfiles que cumplen a la vez el texto, algún tipo de los indicados y algún rango de los indicados

#### Scenario: Filtro vacío
- **WHEN** un usuario autenticado consulta `GET /api/profiles?skillTypes=&experienceRanges=`
- **THEN** la respuesta es idéntica a la de una búsqueda sin esos parámetros

#### Scenario: Perfiles sin etiquetas con un filtro activo
- **WHEN** un usuario autenticado consulta `GET /api/profiles` con un filtro de etiqueta
- **THEN** los perfiles sin esa etiqueta, incluidos los que no tienen etiquetas, no aparecen en `data.content`

#### Scenario: Filtros sin coincidencias
- **WHEN** ningún perfil disponible y visible cumple los filtros
- **THEN** la respuesta es 200 con `data.content` igual a `[]` y `data.page.totalElements` igual a 0

#### Scenario: Paginación y orden con filtros
- **WHEN** un usuario autenticado consulta `GET /api/profiles?skillTypes=CONSTRUCTION&sort=updatedAt,asc&size=2&page=1`
- **THEN** la respuesta es 200 con la segunda página de los perfiles filtrados del actualizado más antiguamente al más reciente, con `id` como desempate y sin repetir elementos entre páginas

#### Scenario: Valor de filtro desconocido
- **WHEN** un usuario autenticado consulta `GET /api/profiles` con un valor de `experienceRanges` o de `skillTypes` que no pertenece a la lista
- **THEN** la respuesta es 400 con `data` `null`, `code` `INVALID_PARAMETER` y `details[0].field` igual al nombre del parámetro, nunca 500

#### Scenario: Filtros sin sesión
- **WHEN** una persona sin sesión válida consulta `GET /api/profiles` con filtros
- **THEN** la respuesta es 401 con `data` `null` y `code` `UNAUTHENTICATED`

### Requirement: Filtros en la página de búsqueda de trabajadores
El sistema SHALL ofrecer en la página «Buscar trabajadores» dos selectores desplegables separados y de selección múltiple, «Años de experiencia» y «Tipo de habilidad», con los valores en español.

#### Scenario: Opciones de los selectores
- **WHEN** el usuario abre la página
- **THEN** «Años de experiencia» ofrece «Menos de 1 año», «1 a 3 años», «3 a 5 años» y «Más de 5 años», y «Tipo de habilidad» ofrece los doce tipos, incluido «Sin habilidades destacadas», con su nombre en español, sin ninguna opción marcada

#### Scenario: Seleccionar varias opciones
- **WHEN** el usuario marca varias opciones en un selector
- **THEN** el selector muestra cuántas hay marcadas, cada opción se puede desmarcar y las marcadas se envían juntas en el mismo parámetro

#### Scenario: Aplicar filtros
- **WHEN** el usuario cambia una selección en cualquiera de los dos selectores
- **THEN** la página solicita la página 0 enviando `experienceRanges` y `skillTypes` solo si tienen opciones marcadas, junto con `q` y `sort`, deshabilita los controles mientras la solicitud está en curso y conserva los resultados anteriores hasta recibir la respuesta

#### Scenario: Cambio de página con filtros
- **WHEN** el usuario cambia de página con filtros marcados
- **THEN** la página solicita esa página con los mismos `q`, `sort` y filtros

#### Scenario: Limpiar filtros
- **WHEN** el usuario pulsa «Limpiar filtros»
- **THEN** se desmarcan todas las opciones y la página solicita la página 0 sin parámetros de etiqueta, conservando `q` y `sort`

#### Scenario: Etiquetas en la tarjeta
- **WHEN** un resultado tiene etiquetas
- **THEN** su tarjeta muestra el rango de experiencia y los tipos de habilidad como etiquetas en español, y no muestra nada para las etiquetas que faltan

#### Scenario: Sin resultados con filtros
- **WHEN** la API responde 200 con `data.content` igual a `[]` y hay filtros marcados
- **THEN** la página indica que no hay trabajadores con esos filtros y ofrece «Limpiar filtros», sin tratarlo como error

### Requirement: Edición de etiquetas en el perfil laboral
El sistema SHALL ofrecer en la pantalla «Perfil laboral» un selector de años de experiencia, opcional, y un selector de tipos de habilidad, obligatorio, para etiquetar el perfil propio.

#### Scenario: Cargar etiquetas guardadas
- **WHEN** el titular abre «Perfil laboral» con etiquetas guardadas
- **THEN** los selectores aparecen con esas opciones marcadas

#### Scenario: Límite de tipos de habilidad
- **WHEN** el titular ya marcó tres tipos de habilidad
- **THEN** las demás opciones del selector quedan deshabilitadas hasta que desmarque alguna

#### Scenario: Guardar etiquetas
- **WHEN** el titular guarda su perfil con etiquetas elegidas
- **THEN** la pantalla envía `experienceRange` y `skillTypes` en `PUT /api/profiles/me` y muestra la confirmación de guardado

#### Scenario: Tipo de habilidad obligatorio
- **WHEN** el titular intenta guardar su perfil sin ningún tipo de habilidad marcado
- **THEN** la pantalla no envía la solicitud, indica que debe elegir al menos un tipo o «Sin habilidades destacadas», y deja el resto del formulario intacto

#### Scenario: Perfil anterior sin etiquetas
- **WHEN** el titular abre «Perfil laboral» con un perfil anterior a este cambio, sin tipos de habilidad
- **THEN** la pantalla muestra el selector sin marcas y un aviso de que debe elegir un tipo para poder guardar y aparecer en las búsquedas filtradas

#### Scenario: Sin habilidades destacadas es exclusivo
- **WHEN** el titular marca «Sin habilidades destacadas»
- **THEN** se desmarcan los demás tipos, y al marcar cualquier otro tipo se desmarca «Sin habilidades destacadas»

#### Scenario: Rango de experiencia opcional
- **WHEN** el titular guarda su perfil con un tipo de habilidad y sin rango de experiencia
- **THEN** el guardado se acepta

### Requirement: Carga del perfil laboral sin bloqueo
La pantalla «Perfil laboral» SHALL dejar de mostrar el estado de carga y habilitar el formulario cuando termina la consulta del perfil propio, tanto si responde como si falla.

#### Scenario: Falla la carga del perfil
- **WHEN** la consulta del perfil propio falla, por ejemplo por un error del servidor o de red
- **THEN** desaparece el estado de carga, la página muestra el error de carga en la parte superior y los campos y el botón de guardado dejan de estar deshabilitados por la carga

#### Scenario: La persona aún no tiene perfil
- **WHEN** la consulta del perfil propio responde sin perfil
- **THEN** desaparece el estado de carga y el formulario queda vacío y habilitado, sin mostrar error

### Requirement: Ubicación de los errores en el perfil laboral
El formulario «Perfil laboral» SHALL mostrar cada error de un campo debajo de ese campo y SHALL mostrar el error general del guardado inmediatamente encima del botón de guardado. El resultado de un guardado exitoso SHALL informarse con un toast.

#### Scenario: Error de validación del servidor con detalle por campo
- **WHEN** el servidor responde `400 VALIDATION_FAILED` con `details` para un campo del formulario, por ejemplo `skills`
- **THEN** el mensaje de ese detalle se muestra debajo del campo correspondiente

#### Scenario: Error general del guardado
- **WHEN** el servidor responde un error que no corresponde a un campo, o falla la red
- **THEN** el mensaje se muestra inmediatamente encima del botón de guardado con `role="alert"`, el botón vuelve a quedar habilitado y la persona puede guardar de nuevo

#### Scenario: Guardado exitoso
- **WHEN** el servidor acepta el perfil
- **THEN** se muestra el toast «Tu perfil laboral se guardó correctamente.» y el formulario no deja un mensaje fijo de éxito

#### Scenario: Campo obligatorio vacío o inválido
- **WHEN** la persona deja vacío o inválido un campo obligatorio después de haberlo tocado
- **THEN** se muestra un mensaje debajo de ese campo, el botón de guardado queda deshabilitado y no se envía ninguna solicitud

#### Scenario: La persona edita un campo con error del servidor
- **WHEN** un campo muestra un error devuelto por el servidor y la persona cambia su valor
- **THEN** ese error del servidor desaparece
