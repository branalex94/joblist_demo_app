## ADDED Requirements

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
