# Spec Delta

## ADDED Requirements

### Requirement: Resultado de guardar la cuenta en la interfaz
La pantalla de cuenta (`/account`) SHALL informar con un toast que los cambios se guardaron y SHALL mostrar el error de un guardado fallido junto al botón de guardar, conservando lo escrito. La pantalla NO SHALL dejar un mensaje fijo de éxito.

#### Scenario: Guardado exitoso
- **WHEN** la persona guarda datos válidos y el servidor responde 200
- **THEN** se muestra el toast «Tus cambios se guardaron.» y la pantalla muestra los datos devueltos por el servidor

#### Scenario: Falla el guardado
- **WHEN** el servidor rechaza el guardado o no responde
- **THEN** el error se muestra junto al botón de guardar con `role="alert"`, los campos conservan lo escrito, el indicador de envío se apaga y la persona puede reintentar, sin toast

#### Scenario: Falla la carga
- **WHEN** falla la consulta de la cuenta
- **THEN** el error se muestra en la pantalla, no en un toast, y no queda un estado de carga

### Requirement: Resultado de la solicitud de verificación de empresa en la interfaz
La pantalla `/company-verification` SHALL informar con un toast que la solicitud quedó pendiente de revisión y SHALL conservar en la pantalla el estado de la verificación («En revisión», «Verificada», «Requiere ajustes» o «Verificación revocada»), que es contenido persistente. El error de un envío fallido SHALL mostrarse junto al botón de envío.

#### Scenario: Enviar la solicitud
- **WHEN** la persona envía una solicitud válida y el servidor responde 201
- **THEN** se muestra el toast «La solicitud quedó pendiente de revisión.» y la pantalla muestra el estado «En revisión» con los datos de la solicitud

#### Scenario: Falla el envío
- **WHEN** el servidor rechaza la solicitud, por ejemplo con un detalle de campo, o no responde
- **THEN** el error de campo se muestra bajo su campo y el general junto al botón de envío, lo escrito se conserva y no se muestra un toast

#### Scenario: Sin mensaje fijo
- **WHEN** la solicitud se envía con éxito
- **THEN** la pantalla no deja un mensaje fijo de éxito encima del formulario

### Requirement: Verificación del teléfono en el registro desde la interfaz
La pantalla de registro (`/register`) SHALL informar con un toast, que sobrevive a la navegación, que el teléfono quedó verificado, y SHALL mantener en la pantalla el aviso de reenvío del código, que es una instrucción que la persona debe poder releer.

#### Scenario: Teléfono verificado
- **WHEN** la persona envía el código vigente y el servidor responde 200
- **THEN** la interfaz navega a `/login` y allí se muestra el toast «Teléfono verificado. Ya puedes iniciar sesión.», que sigue visible tras la navegación

#### Scenario: Reenviar el código
- **WHEN** la persona pide otro código
- **THEN** la pantalla muestra «Si puedes recibir otro código, te lo enviaremos en breve.» junto al formulario del código, con `role="status"`, sin un toast, y el texto no revela si el teléfono existe

#### Scenario: Falla la verificación o el reenvío
- **WHEN** el código es inválido, el servidor rechaza la operación o no responde
- **THEN** el error se muestra en la pantalla junto al formulario del código, el indicador de envío se apaga y la persona puede reintentar, sin toast

#### Scenario: El aviso se limpia
- **WHEN** la persona vuelve a enviar el código o a pedir otro
- **THEN** desaparecen el aviso de reenvío y el error anteriores
