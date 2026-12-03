# Spec Delta

## MODIFIED Requirements

### Requirement: Suspender y restaurar desde la pantalla de cuentas
«Suspender» y «Restaurar» de la pantalla de cuentas SHALL abrir el diálogo de acción con el motivo obligatorio y SHALL informar su resultado con un toast. El diálogo de suspender SHALL ofrecer además la duración como campo propio: permanente, 1, 7 o 30 días. La pantalla NO SHALL tener un campo de motivo propio ni un mensaje fijo de resultado.

#### Scenario: Suspender con motivo
- **WHEN** la persona elige «Suspender» en una cuenta, escribe un motivo en el diálogo «Suspender a <nombre>», deja la duración «Permanente» y confirma
- **THEN** la interfaz envía `PATCH /api/admin/accounts/{id}/suspension` con `suspendedUntil` nulo y el motivo recortado y, al recibir 200, cierra el diálogo, reemplaza la cuenta por la de la respuesta y muestra el toast «Se suspendió a <nombre> de forma permanente.»

#### Scenario: Restaurar con motivo
- **WHEN** la persona elige «Restaurar» en una cuenta suspendida, escribe un motivo en el diálogo «Restaurar a <nombre>» y confirma
- **THEN** la interfaz envía `PATCH /api/admin/accounts/{id}/restore` con el motivo recortado y, al recibir 200, cierra el diálogo, reemplaza la cuenta por la de la respuesta y muestra el toast «Se restauró a <nombre>.»

#### Scenario: El diálogo de suspender es destructivo
- **WHEN** se abre el diálogo para suspender
- **THEN** su botón usa el estilo destructivo y el diálogo explica que la cuenta perderá el acceso y se cerrarán sus sesiones

#### Scenario: Suspender o restaurar sin motivo
- **WHEN** la persona confirma el diálogo de suspender o de restaurar con el motivo vacío o solo de espacios
- **THEN** la interfaz no envía la solicitud y muestra bajo el campo del motivo «Escribe el motivo de la suspensión.» o «Escribe el motivo de la restauración.»

#### Scenario: El servidor rechaza la acción
- **WHEN** el servidor rechaza suspender, por ejemplo con `LAST_ACTIVE_ADMIN`, o restaurar
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones, el motivo escrito y la duración elegida, y la cuenta no cambia

#### Scenario: El foco tras cambiar los botones de la fila
- **WHEN** el diálogo se cierra y la cuenta cambió sus botones, porque suspender reemplaza «Advertir» y «Suspender» por «Restaurar» y restaurar hace lo contrario
- **THEN** el foco va al primer botón de la fila de esa cuenta

#### Scenario: Sin campo ni mensaje fijos
- **WHEN** un moderador abre la pantalla de cuentas
- **THEN** la página no muestra un campo de motivo compartido ni deja un mensaje fijo tras una acción

#### Scenario: Elegir la duración de la suspensión
- **WHEN** se abre el diálogo para suspender
- **THEN** ofrece el selector «Duración» con «Permanente», «1 día», «7 días» y «30 días», con «Permanente» elegida, y no ofrece una fecha libre

#### Scenario: Suspender por un número de días
- **WHEN** la persona elige «7 días», escribe un motivo y confirma
- **THEN** la interfaz envía `suspendedUntil` en ISO-8601 UTC con la fecha del momento de confirmar más 7 días, al recibir 200 cierra el diálogo, reemplaza la cuenta por la de la respuesta y muestra el toast «Se suspendió a <nombre> por 7 días.»

#### Scenario: La duración se calcula al confirmar
- **WHEN** la persona abre el diálogo, elige «1 día» y confirma un rato después
- **THEN** `suspendedUntil` es un día después del momento de confirmar, no del de abrir el diálogo

#### Scenario: La duración no pasa a otra cuenta
- **WHEN** la persona elige «30 días» en el diálogo de una cuenta, cancela y abre el diálogo de otra
- **THEN** el selector está en «Permanente» y el motivo, vacío

#### Scenario: Envío en curso
- **WHEN** la suspensión se está enviando
- **THEN** el selector de duración y los botones del diálogo quedan deshabilitados, el diálogo no se puede cerrar y vuelven a estar disponibles si el servidor responde con un error

## ADDED Requirements

### Requirement: Tipo de suspensión en el listado de cuentas
La pantalla de cuentas SHALL indicar en cada cuenta suspendida si la suspensión es temporal, con su fecha y hora de fin, o permanente, junto al motivo actual.

#### Scenario: Cuenta con suspensión temporal
- **WHEN** una cuenta está suspendida y su `suspendedUntil` trae una fecha
- **THEN** su fila muestra «Suspendida hasta» seguido de esa fecha y hora en la zona horaria de la persona

#### Scenario: Cuenta con suspensión permanente
- **WHEN** una cuenta está suspendida y su `suspendedUntil` es nulo
- **THEN** su fila muestra «Suspensión permanente»

#### Scenario: Cuenta que no está suspendida
- **WHEN** una cuenta está activa
- **THEN** su fila no muestra información de suspensión

#### Scenario: Tras suspender
- **WHEN** la suspensión se confirma con éxito
- **THEN** la fila de la cuenta muestra su tipo y su fecha de fin con los datos de la respuesta del servidor, sin recargar el listado
