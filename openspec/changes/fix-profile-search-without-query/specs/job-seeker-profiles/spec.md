# Spec Delta

## MODIFIED Requirements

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
