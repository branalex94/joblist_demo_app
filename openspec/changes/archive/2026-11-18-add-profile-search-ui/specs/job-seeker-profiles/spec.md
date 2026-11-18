# Spec Delta

## ADDED Requirements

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
