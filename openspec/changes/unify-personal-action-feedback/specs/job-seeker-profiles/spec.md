# Spec Delta

## MODIFIED Requirements

### Requirement: Ubicación de los errores en el perfil laboral
El formulario «Perfil laboral» SHALL mostrar cada error de un campo debajo de ese campo y SHALL mostrar el error general del guardado inmediatamente encima del botón de guardado. El resultado de un guardado exitoso SHALL informarse con un toast.

#### Scenario: Error de validación del servidor con detalle por campo
- **WHEN** el servidor responde `400 VALIDATION_FAILED` con `details` para un campo del formulario, por ejemplo `skills`
- **THEN** el mensaje de ese detalle se muestra debajo del campo correspondiente

#### Scenario: Error general del guardado
- **WHEN** el servidor responde un error que no corresponde a un campo, o falla la red
- **THEN** el mensaje se muestra inmediatamente encima del botón de guardado con `role="alert"`, el botón vuelve a quedar habilitado y la persona puede guardar de nuevo

#### Scenario: Guardado exitoso
- **WHEN** el servidor acepta el perfil
- **THEN** se muestra el toast «Tu perfil laboral se guardó correctamente.» y el formulario no deja un mensaje fijo de éxito

#### Scenario: Campo obligatorio vacío o inválido
- **WHEN** la persona deja vacío o inválido un campo obligatorio después de haberlo tocado
- **THEN** se muestra un mensaje debajo de ese campo, el botón de guardado queda deshabilitado y no se envía ninguna solicitud

#### Scenario: La persona edita un campo con error del servidor
- **WHEN** un campo muestra un error devuelto por el servidor y la persona cambia su valor
- **THEN** ese error del servidor desaparece
