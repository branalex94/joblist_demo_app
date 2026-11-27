# Spec Delta

## MODIFIED Requirements

### Requirement: Advertir desde la pantalla de cuentas
La pantalla de cuentas (`/admin/users`) SHALL mostrar el número de advertencias de cada cuenta y ofrecer «Advertir» en las cuentas que no están suspendidas. «Advertir» SHALL abrir el diálogo de acción, que pide el motivo y cuyo resultado se informa con un toast.

#### Scenario: Mostrar las advertencias
- **WHEN** un moderador abre la pantalla de cuentas
- **THEN** cada cuenta muestra «Advertencias: N» con su `warningCount`

#### Scenario: Advertir con motivo
- **WHEN** la persona elige «Advertir» en una cuenta, escribe un motivo en el diálogo «Advertir a <nombre>» y confirma
- **THEN** la interfaz envía `POST /api/admin/accounts/{id}/warnings` con el motivo recortado y, al recibir 201, cierra el diálogo, suma una advertencia al conteo de esa cuenta y muestra el toast «Se advirtió a <nombre>.»

#### Scenario: El diálogo explica la consecuencia
- **WHEN** se abre el diálogo para advertir
- **THEN** indica en una línea que la persona recibirá un aviso con ese motivo

#### Scenario: Advertir sin motivo
- **WHEN** la persona confirma el diálogo de advertir con el motivo vacío o solo de espacios
- **THEN** la interfaz no envía la solicitud y muestra bajo el campo del motivo «Escribe el motivo de la advertencia.»

#### Scenario: Cuenta suspendida
- **WHEN** una cuenta está suspendida
- **THEN** la interfaz ofrece «Restaurar» y no ofrece «Advertir» para ella

#### Scenario: Advertencia en curso
- **WHEN** la advertencia se está enviando
- **THEN** el diálogo bloquea su cierre, no permite una segunda solicitud y apaga «Enviando…» al terminar, también si falla

#### Scenario: Falla al advertir
- **WHEN** el servidor rechaza o falla al advertir
- **THEN** el diálogo sigue abierto con el mensaje de error junto a sus botones y el motivo escrito, el conteo no cambia y permite reintentar

## ADDED Requirements

### Requirement: Suspender y restaurar desde la pantalla de cuentas
«Suspender» y «Restaurar» de la pantalla de cuentas SHALL abrir el diálogo de acción con el motivo obligatorio y SHALL informar su resultado con un toast. La pantalla NO SHALL tener un campo de motivo propio ni un mensaje fijo de resultado.

#### Scenario: Suspender con motivo
- **WHEN** la persona elige «Suspender» en una cuenta, escribe un motivo en el diálogo «Suspender a <nombre>» y confirma
- **THEN** la interfaz envía `PATCH /api/admin/accounts/{id}/suspension` con `suspendedUntil` nulo y el motivo recortado y, al recibir 200, cierra el diálogo, reemplaza la cuenta por la de la respuesta y muestra el toast «Se suspendió a <nombre>.»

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
- **THEN** el diálogo sigue abierto con el mensaje del servidor junto a sus botones y el motivo escrito, y la cuenta no cambia

#### Scenario: El foco tras cambiar los botones de la fila
- **WHEN** el diálogo se cierra y la cuenta cambió sus botones, porque suspender reemplaza «Advertir» y «Suspender» por «Restaurar» y restaurar hace lo contrario
- **THEN** el foco va al primer botón de la fila de esa cuenta

#### Scenario: Sin campo ni mensaje fijos
- **WHEN** un moderador abre la pantalla de cuentas
- **THEN** la página no muestra un campo de motivo compartido ni deja un mensaje fijo tras una acción
