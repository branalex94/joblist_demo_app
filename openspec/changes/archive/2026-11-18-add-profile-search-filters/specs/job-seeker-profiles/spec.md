# Spec Delta

## ADDED Requirements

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
