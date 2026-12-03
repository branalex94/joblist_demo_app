# Spec Delta

## MODIFIED Requirements

### Requirement: Motivo dentro del diálogo
El diálogo SHALL pedir el motivo en su propio campo, obligatorio u opcional según la acción, con un máximo y un contador, y SHALL enviarlo recortado. La obligatoriedad SHALL poder depender de un campo propio de la acción. Un motivo obligatorio vacío o solo de espacios NO SHALL enviarse y SHALL mostrar el error bajo el campo.

#### Scenario: Motivo obligatorio vacío
- **WHEN** la persona confirma con el motivo vacío o solo de espacios en una acción que lo exige
- **THEN** no se envía nada, el campo se marca como inválido, bajo él aparece el mensaje de esa acción (por ejemplo «Escribe el motivo de la advertencia.») y el campo recibe el foco

#### Scenario: El error del campo se limpia
- **WHEN** la persona empieza a escribir en un campo marcado como inválido
- **THEN** el error del campo desaparece

#### Scenario: Motivo opcional
- **WHEN** la acción tiene el motivo opcional y la persona confirma sin escribirlo
- **THEN** la operación se ejecuta sin motivo

#### Scenario: Máximo del motivo
- **WHEN** la persona escribe en el campo del motivo
- **THEN** un contador indica cuántos caracteres quedan y el campo no admite más que el máximo de la acción

#### Scenario: Motivo recortado
- **WHEN** la persona escribe «  Lenguaje ofensivo  » y confirma
- **THEN** la operación recibe «Lenguaje ofensivo»

#### Scenario: Obligatoriedad que depende de un campo propio
- **WHEN** la pantalla indica que el motivo es obligatorio solo con cierto valor de un campo propio, como la explicación al reportar con la categoría «Otro (indicar)»
- **THEN** el campo muestra «(opcional)» mientras no sea obligatorio, deja de mostrarlo y exige el texto cuando lo es, y confirmar vacío en ese caso muestra el error bajo el campo sin enviar nada

### Requirement: Las pantallas de acciones no vuelven al patrón anterior
El build SHALL fallar si una pantalla cubierta pide un motivo con un `<textarea` fuera de un diálogo, informa el resultado de una operación con una señal de mensaje fijo (`message`, `success`, `successMessage`, `formMessage`, `reasonError` u `outcome`) o usa `window.prompt` o `window.confirm`. La comprobación SHALL formar parte de `npm test` y SHALL indicar el archivo y la línea. La lista de pantallas cubiertas SHALL estar en un solo lugar y una excepción SHALL declararse con su razón.

#### Scenario: Un motivo fuera de un diálogo
- **WHEN** la plantilla de una pantalla cubierta contiene un `<textarea`
- **THEN** la comprobación falla con el archivo y la línea, y explica que el motivo se pide en el diálogo de acción

#### Scenario: Un mensaje fijo de resultado
- **WHEN** el componente de una pantalla cubierta declara una señal `message`, `success`, `successMessage`, `formMessage`, `reasonError` u `outcome`
- **THEN** la comprobación falla con el archivo y la línea, y explica que el resultado se informa con un toast

#### Scenario: Una ventana del navegador
- **WHEN** una pantalla cubierta llama a `window.prompt` o `window.confirm`
- **THEN** la comprobación falla con el archivo y la línea

#### Scenario: Lo que se queda en la pantalla
- **WHEN** una pantalla cubierta declara `loadError` o un campo de formulario que no es un motivo
- **THEN** la comprobación no falla

#### Scenario: Pantallas cubiertas
- **WHEN** se ejecuta la comprobación
- **THEN** cubre las pantallas de moderación (`/admin/users`, `/admin/reports`, `/admin/offers`, `/admin/company-verifications` y `/admin/categories`) y las personales (`/my-offers`, las postulaciones recibidas, la acción de reportar, `/account`, `/company-verification`, `/register`, `/publish-offer` y `/job-profile`), y una pantalla fuera de esa lista no se comprueba

#### Scenario: La comprobación se prueba a sí misma
- **WHEN** se ejecutan las pruebas del proyecto
- **THEN** la comprobación tiene pruebas con una plantilla y un componente que la incumplen y otros que la cumplen, de modo que dejar de detectar el patrón anterior también hace fallar el build

#### Scenario: Una excepción declarada
- **WHEN** una pantalla cubierta tiene un `<textarea` que no es un motivo, como la descripción de una oferta o la presentación de un perfil
- **THEN** la excepción se declara por archivo y regla con su razón, la comprobación no falla por ese archivo y regla y sí sigue comprobando las demás reglas del archivo
