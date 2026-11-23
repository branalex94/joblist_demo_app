## MODIFIED Requirements

### Requirement: Reporte de publicaciones y usuarios
El sistema SHALL permitir que usuarios autenticados reporten publicaciones o usuarios mediante una categoría válida para el tipo de objetivo y, cuando corresponda, una explicación.

#### Scenario: Reporte recibido
- **WHEN** un usuario envía un reporte válido
- **THEN** el sistema registra reportante, objetivo, categoría, fecha y explicación suministrada
- **AND** responde `201` con el sobre `ApiResponse` completo (`data` con el reporte, `code` `OK`, `msg`, `details` vacío, `timestamp` y `path`)

#### Scenario: Reporte duplicado
- **WHEN** un usuario intenta reportar repetidamente el mismo objetivo mientras su reporte previo sigue vigente
- **THEN** el sistema evita contar reportes duplicados de ese usuario como reportantes únicos
- **AND** responde `409` con `code` `REPORT_ALREADY_OPEN` y `data` nulo

## ADDED Requirements

### Requirement: Categorías de reporte de publicaciones
El sistema SHALL ofrecer para una publicación las categorías `SUSPICIOUS_OFFER` (oferta sospechosa), `FALSE_INFORMATION` (información falsa), `INAPPROPRIATE_CONTENT` (contenido inapropiado), `SCAM` (posible estafa), `SPAM`, `ILLEGAL` (contenido prohibido), `PRIVACY` (datos personales) y `OTHER` (otro).

#### Scenario: Reporte de oferta con categoría propia de ofertas
- **WHEN** un usuario verificado reporta una oferta con la categoría `SCAM`
- **THEN** el sistema responde `201` con el reporte en `data` y su categoría `SCAM`

#### Scenario: Reporte de oferta con categoría de usuarios
- **WHEN** un usuario reporta una oferta con la categoría `IMPERSONATION`
- **THEN** el sistema responde `400` con `code` `REPORT_CATEGORY_NOT_ALLOWED`, `data` nulo y `details` con `{ field: "category", code: "REPORT_CATEGORY_NOT_ALLOWED", msg }`
- **AND** no registra el reporte

### Requirement: Categorías de reporte de usuarios
El sistema SHALL ofrecer para un usuario las categorías `IMPERSONATION` (suplantación), `HARASSMENT` (acoso), `SUSPICIOUS_BEHAVIOR` (comportamiento sospechoso), `SCAM_ATTEMPT` (intento de estafa), `PRIVACY` (datos personales) y `OTHER` (otro). `ILLEGAL` no aplica a usuarios.

#### Scenario: Reporte de usuario con categoría propia de usuarios
- **WHEN** un usuario verificado reporta a otra cuenta con la categoría `HARASSMENT`
- **THEN** el sistema responde `201` con el reporte en `data` y su categoría `HARASSMENT`

#### Scenario: Reporte de usuario con categoría de ofertas
- **WHEN** un usuario reporta a otra cuenta con la categoría `FALSE_INFORMATION` o `ILLEGAL`
- **THEN** el sistema responde `400` con `code` `REPORT_CATEGORY_NOT_ALLOWED`, `data` nulo y `details` con `{ field: "category", code: "REPORT_CATEGORY_NOT_ALLOWED", msg }`
- **AND** no registra el reporte

#### Scenario: Categoría retirada o desconocida
- **WHEN** un usuario envía un reporte con una categoría que ya no existe, como `FRAUD`, `MISLEADING` o `ABUSIVE`, o con un texto desconocido
- **THEN** el sistema responde `400` con `code` `MALFORMED_REQUEST` y `data` nulo, como para cualquier valor desconocido de un campo cerrado del cuerpo
- **AND** no registra el reporte

### Requirement: Explicación obligatoria en la categoría Otro
El sistema SHALL exigir una explicación no vacía, tras quitar los espacios sobrantes, cuando la categoría del reporte sea `OTHER`, y SHALL aceptar la explicación como opcional en las demás categorías.

#### Scenario: Otro sin explicación
- **WHEN** un usuario envía un reporte con la categoría `OTHER` y la explicación ausente o en blanco
- **THEN** el sistema responde `400` con `code` `REPORT_EXPLANATION_REQUIRED`, `data` nulo y `details` con `{ field: "explanation", code: "REPORT_EXPLANATION_REQUIRED", msg }`
- **AND** no registra el reporte

#### Scenario: Otro con explicación
- **WHEN** un usuario envía un reporte con la categoría `OTHER` y una explicación con texto
- **THEN** el sistema responde `201` y conserva la explicación sin espacios sobrantes

#### Scenario: Otra categoría sin explicación
- **WHEN** un usuario envía un reporte con la categoría `SPAM` y sin explicación
- **THEN** el sistema responde `201` con el reporte

### Requirement: Validación de la categoría antes del objetivo
El sistema SHALL validar la categoría y la explicación del reporte antes de buscar el objetivo, y SHALL responder con el error de categoría aunque el objetivo no exista.

#### Scenario: Categoría inválida y objetivo inexistente
- **WHEN** un usuario reporta una oferta inexistente con una categoría de usuarios
- **THEN** el sistema responde `400` con `code` `REPORT_CATEGORY_NOT_ALLOWED` y no `404`

### Requirement: Migración de las categorías de reportes existentes
El sistema SHALL conservar todos los reportes existentes, con su estado y su historial, y SHALL reasignarles la categoría equivalente según su tipo de objetivo al desplegar el cambio.

#### Scenario: Reporte de oferta migrado
- **WHEN** existen reportes de ofertas con las categorías `FRAUD`, `SPAM`, `MISLEADING`, `ABUSIVE`, `ILLEGAL`, `PRIVACY` y `OTHER`
- **THEN** quedan con `SCAM`, `SPAM`, `FALSE_INFORMATION`, `INAPPROPRIATE_CONTENT`, `ILLEGAL`, `PRIVACY` y `OTHER` respectivamente

#### Scenario: Reporte de usuario migrado
- **WHEN** existen reportes de usuarios con las categorías `FRAUD`, `SPAM`, `MISLEADING`, `ABUSIVE`, `ILLEGAL`, `PRIVACY` y `OTHER`
- **THEN** quedan con `SCAM_ATTEMPT`, `SUSPICIOUS_BEHAVIOR`, `SUSPICIOUS_BEHAVIOR`, `HARASSMENT`, `OTHER`, `PRIVACY` y `OTHER` respectivamente

#### Scenario: Reportes migrados sin pérdida
- **WHEN** termina la migración
- **THEN** el número de reportes, sus estados, explicaciones, resoluciones y claves de deduplicación son los mismos que antes
- **AND** ningún reporte conserva una categoría retirada

### Requirement: Categorías de reporte en español en el panel de moderación
El panel de reportes SHALL mostrar cada categoría con su rótulo en español y el tipo de objetivo como «Oferta» o «Usuario», sin mostrar el identificador técnico.

#### Scenario: Reporte de oferta en el panel
- **WHEN** un moderador abre la lista de reportes abiertos y hay un reporte de oferta con categoría `FALSE_INFORMATION`
- **THEN** la fila muestra «Oferta #id · Información falsa»

#### Scenario: Reporte de usuario en el panel
- **WHEN** hay un reporte de usuario con categoría `IMPERSONATION`
- **THEN** la fila muestra «Usuario #id · Suplantación»
