# Spec Delta

## ADDED Requirements

### Requirement: Reintento tras un error en el formulario de publicación
El formulario de publicación y edición de ofertas SHALL volver a permitir el envío cuando una solicitud de guardado termina con error, y SHALL dejar de mostrar el estado de carga cuando falla la carga de la oferta que se edita.

#### Scenario: El servidor rechaza el guardado
- **WHEN** la persona envía el formulario y el servidor responde un error, por ejemplo `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` o un fallo de red
- **THEN** la página muestra el error, el botón de envío vuelve a su texto normal y queda habilitado en cuanto el formulario sea válido, y la persona puede corregir y enviar de nuevo sin recargar la página

#### Scenario: Guardado en curso
- **WHEN** la solicitud de guardado está en curso
- **THEN** el botón de envío queda deshabilitado y muestra «Guardando…»

#### Scenario: Falla la carga de la oferta que se edita
- **WHEN** la persona abre la edición de una oferta y la consulta de sus ofertas falla
- **THEN** desaparece «Cargando formulario…» y la página muestra el error de carga

### Requirement: Validación del rango salarial en el formulario de publicación
El formulario de publicación y edición de ofertas SHALL rechazar, antes de enviar, un salario mínimo mayor que el salario máximo, con el mensaje «El salario mínimo no puede superar al máximo.» debajo de los campos de salario.

#### Scenario: Mínimo mayor que el máximo
- **WHEN** la persona escribe un salario mínimo mayor que el máximo
- **THEN** se muestra «El salario mínimo no puede superar al máximo.» debajo de los campos de salario, el botón de envío queda deshabilitado y no se envía ninguna solicitud

#### Scenario: La persona corrige el rango
- **WHEN** la persona corrige el salario para que el mínimo sea menor o igual que el máximo
- **THEN** desaparece el mensaje del rango y el botón de envío vuelve a habilitarse si el resto del formulario es válido

#### Scenario: Solo uno de los dos salarios
- **WHEN** la persona deja vacío el salario mínimo o el máximo
- **THEN** el rango no se valida y el formulario puede enviarse

#### Scenario: El servidor rechaza el rango
- **WHEN** el servidor responde `400 SALARY_RANGE_INVALID`
- **THEN** su mensaje se muestra debajo de los campos de salario, no como error general

### Requirement: Ubicación de los errores en el formulario de publicación
El formulario de publicación y edición de ofertas SHALL mostrar cada error de un campo debajo de ese campo y SHALL mostrar el error general del envío, el aviso para verificar la empresa y el mensaje de éxito inmediatamente encima del botón de envío.

#### Scenario: Error de validación del servidor con detalle por campo
- **WHEN** el servidor responde `400 VALIDATION_FAILED` con `details` para un campo del formulario, por ejemplo `contactEmail`
- **THEN** el mensaje de ese detalle se muestra debajo del campo correspondiente

#### Scenario: Error general del envío
- **WHEN** el servidor responde un error que no corresponde a un campo, por ejemplo un `409` o un fallo de red
- **THEN** el mensaje se muestra inmediatamente encima del botón de envío con `role="alert"`, no en la parte superior de la página

#### Scenario: Se requiere empresa verificada
- **WHEN** el servidor responde `403 VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`
- **THEN** el mensaje y el enlace «Verificar mi empresa» se muestran inmediatamente encima del botón de envío

#### Scenario: Guardado exitoso
- **WHEN** el servidor acepta la oferta
- **THEN** el mensaje con el estado de la oferta se muestra inmediatamente encima del botón de envío

#### Scenario: Un nuevo envío limpia los errores anteriores
- **WHEN** la persona vuelve a enviar el formulario
- **THEN** desaparecen los errores del servidor del envío anterior, tanto los de campo como el general

#### Scenario: Campo obligatorio vacío o inválido
- **WHEN** la persona deja vacío o inválido un campo obligatorio después de haberlo tocado
- **THEN** se muestra un mensaje debajo de ese campo, el botón de envío queda deshabilitado y no se envía ninguna solicitud

#### Scenario: La persona edita un campo con error del servidor
- **WHEN** un campo muestra un error devuelto por el servidor y la persona cambia su valor
- **THEN** ese error del servidor desaparece
