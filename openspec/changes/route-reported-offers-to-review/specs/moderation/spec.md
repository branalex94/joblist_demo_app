## MODIFIED Requirements

### Requirement: Umbral de revisión de publicaciones
El sistema SHALL enviar a revisión una publicación activa cuando alcance el umbral configurable de reportes abiertos de personas distintas (por defecto, tres), sin considerar los reportes ya resueltos o descartados.

#### Scenario: Se alcanza el umbral
- **WHEN** el número de personas distintas con un reporte abierto sobre una oferta `ACTIVE` llega al umbral
- **THEN** el sistema envía la oferta a revisión y la agrega a la cola de moderación, como se describe en «Envío a revisión por reportes»

#### Scenario: Por debajo del umbral
- **WHEN** una oferta `ACTIVE` tiene menos reportes abiertos que el umbral
- **THEN** la oferta sigue `ACTIVE` y pública

#### Scenario: Oferta que no está activa
- **WHEN** una oferta `HIDDEN`, `REJECTED`, `CLOSED`, `INACTIVE`, `WITHDRAWN` o ya `PENDING_REVIEW` alcanza el umbral
- **THEN** el sistema no cambia su estado ni vuelve a avisar al autor, y los reportes quedan abiertos

#### Scenario: Reportes descartados no cuentan
- **WHEN** una oferta tuvo reportes que un moderador resolvió o descartó
- **THEN** solo los reportes abiertos cuentan para el umbral

#### Scenario: Umbral configurable
- **WHEN** el valor de `APP_MODERATION_OFFER_REPORT_THRESHOLD` es 5
- **THEN** una oferta `ACTIVE` pasa a revisión con el quinto reporte abierto y no antes

## ADDED Requirements

### Requirement: Envío a revisión por reportes
Al alcanzar el umbral, el sistema SHALL pasar la oferta a `PENDING_REVIEW`, marcarla como reportada, registrar la acción con el actor `SYSTEM` y avisar al autor de que su oferta está en revisión por reportes, sin revelar quiénes reportaron.

#### Scenario: La oferta deja de ser pública
- **WHEN** una oferta `ACTIVE` alcanza el umbral
- **THEN** su estado es `PENDING_REVIEW`, `GET /offers/{offerId}` responde `404` con `code` `OFFER_NOT_FOUND` y deja de aparecer en `GET /offers`

#### Scenario: Registro y aviso
- **WHEN** el sistema envía una oferta a revisión por reportes
- **THEN** `GET /admin/actions` muestra una acción `SENT_TO_REVIEW` sobre la oferta con actor `SYSTEM` y el número de reportes en el motivo
- **AND** el autor recibe un aviso con esa acción y ese motivo, que no incluye la identidad ni las explicaciones de quienes reportaron

#### Scenario: Aparece en la cola de moderación
- **WHEN** un moderador envía `GET /admin/offers` sin `status`
- **THEN** la oferta enviada a revisión por reportes aparece en la cola de pendientes, indicada como reportada

#### Scenario: Reportes simultáneos
- **WHEN** dos reportes que cruzan el umbral llegan a la vez
- **THEN** la oferta pasa a revisión una sola vez, con un solo registro y un solo aviso

### Requirement: Cascada de los reportes al decidir sobre una oferta
Cuando un moderador decide sobre una oferta, el sistema SHALL resolver en la misma operación todos los reportes abiertos de esa oferta con el mismo motivo: `RESOLVED` al rechazarla u ocultarla, y `DISMISSED` al aprobarla, restaurarla o cerrarla. La cascada SHALL aplicarse a cualquier vía de decisión, incluida la resolución de un reporte con acción.

#### Scenario: Rechazar u ocultar
- **WHEN** un moderador rechaza u oculta una oferta con tres reportes abiertos
- **THEN** los tres reportes quedan `RESOLVED` con el motivo de la decisión
- **AND** cada persona que reportó recibe el aviso de resolución con ese motivo, y el historial registra la resolución de cada reporte

#### Scenario: Aprobar o restaurar
- **WHEN** un moderador aprueba o restaura una oferta reportada
- **THEN** sus reportes abiertos quedan `DISMISSED` con el motivo de la decisión, la oferta deja de estar marcada como reportada y las personas que reportaron reciben el aviso

#### Scenario: Cerrar
- **WHEN** un moderador cierra una oferta con reportes abiertos
- **THEN** los reportes quedan `DISMISSED` con un motivo que indica que la oferta se cerró, y no cuentan como reportes válidos

#### Scenario: Resolver un reporte con acción
- **WHEN** un moderador resuelve un reporte de una oferta con la acción `HIDE` y la oferta tiene otros dos reportes abiertos
- **THEN** el reporte elegido y los otros dos quedan `RESOLVED`, cada uno con su aviso, y la oferta queda `HIDDEN`

#### Scenario: Descartar un reporte no decide sobre la oferta
- **WHEN** un moderador descarta un reporte sin acción
- **THEN** los demás reportes abiertos de la oferta siguen abiertos y la oferta no cambia

#### Scenario: Una decisión que falla no resuelve nada
- **WHEN** la decisión sobre la oferta no puede aplicarse, por ejemplo `409` `OFFER_STATE_INVALID`
- **THEN** ningún reporte cambia de estado y no se registra ni avisa nada

#### Scenario: Sin reportes
- **WHEN** un moderador decide sobre una oferta sin reportes abiertos
- **THEN** la decisión se aplica como hasta ahora, sin registros ni avisos de reportes

### Requirement: Cola de reportes con el mismo umbral
La cola agrupada de reportes SHALL marcar `reviewRequired` en las ofertas cuyo número de reportes abiertos alcanza el mismo umbral configurable que envía las ofertas a revisión.

#### Scenario: Marca de revisión requerida
- **WHEN** un moderador consulta `GET /admin/reports/queue` y una oferta alcanza el umbral
- **THEN** su elemento lleva `reviewRequired` verdadero y el de una oferta por debajo, falso

### Requirement: Marca de oferta reportada en el panel de moderación
La tarjeta de una oferta reportada en el panel de moderación SHALL indicarlo con la marca «Reportada» y un enlace a los reportes abiertos.

#### Scenario: Oferta enviada a revisión por reportes
- **WHEN** un moderador abre `/admin/offers` y hay una oferta reportada pendiente de revisión
- **THEN** su tarjeta muestra «Reportada» y el enlace «Ver reportes», que abre `/admin/reports`

#### Scenario: Oferta que no está reportada
- **WHEN** la tarjeta es de una oferta que nunca se marcó por reportes
- **THEN** no muestra la marca ni el enlace

#### Scenario: Después de decidir
- **WHEN** el moderador aprueba, rechaza, oculta, restaura o cierra la oferta reportada
- **THEN** la tarjeta deja de mostrar la marca
