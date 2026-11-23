## ADDED Requirements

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
