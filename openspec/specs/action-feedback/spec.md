# action-feedback Specification

## Purpose

Define cómo se piden y se confirman las acciones que afectan a un registro concreto y cómo se informa su resultado, de modo que toda pantalla se comporte igual y la persona sepa siempre sobre qué actúa y si funcionó.

## Requirements

### Requirement: Diálogo para una acción sobre un registro
La interfaz SHALL ejecutar toda acción que afecte a una fila de un listado o a un registro concreto en un diálogo modal que nombra la acción y el registro, explica en una línea la consecuencia y ofrece «Cancelar» y el botón de la acción. NO SHALL pedir el motivo con un campo compartido de la página.

#### Scenario: Abrir el diálogo
- **WHEN** la persona elige una acción sobre un registro
- **THEN** se abre un diálogo con el título «<Acción> a <registro>» (por ejemplo «Advertir a Ana Torres»), la consecuencia en una línea, «Cancelar» y el botón con el nombre de la acción, y el resto de la página queda inactivo

#### Scenario: Nace vacío
- **WHEN** la persona abre el diálogo de otro registro después de haber escrito un motivo en el anterior
- **THEN** el campo del motivo está vacío

#### Scenario: Cancelar
- **WHEN** la persona elige «Cancelar» o pulsa Escape y no hay un envío en curso
- **THEN** el diálogo se cierra sin enviar nada y sin mostrar un toast

#### Scenario: Clic fuera del diálogo
- **WHEN** la persona hace clic fuera del diálogo
- **THEN** el diálogo sigue abierto y el motivo escrito no se pierde

#### Scenario: Confirmación sin motivo
- **WHEN** la acción no pide motivo, como cerrar una oferta propia
- **THEN** el diálogo muestra solo el título, la consecuencia y los botones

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

### Requirement: Envío, errores y cierre del diálogo
Al confirmar, el diálogo SHALL ejecutar la operación, indicar que está enviando, deshabilitar sus botones, bloquear su cierre y apagar ese estado al terminar, con éxito o con error. Si falla SHALL mostrar el error junto a los botones, conservar lo escrito y seguir abierto; si tiene éxito SHALL cerrarse y entregar el resultado a quien lo abrió.

#### Scenario: Envío en curso
- **WHEN** la persona confirma y la operación está en curso
- **THEN** el botón de la acción dice «Enviando…», los botones quedan deshabilitados, Escape y «Cancelar» no cierran el diálogo y no se envía una segunda solicitud

#### Scenario: Éxito
- **WHEN** la operación tiene éxito
- **THEN** el diálogo se cierra, la pantalla que lo abrió recibe el resultado y se muestra un toast de éxito con su mensaje

#### Scenario: Error de la operación
- **WHEN** el servidor rechaza la operación con un mensaje
- **THEN** el diálogo sigue abierto, muestra ese mensaje junto a los botones con `role="alert"`, conserva el motivo escrito y permite reintentar con los botones habilitados

#### Scenario: Falla sin mensaje del servidor
- **WHEN** la operación falla sin una respuesta del servidor, por ejemplo por la red
- **THEN** el diálogo muestra un mensaje general junto a los botones y permite reintentar

#### Scenario: El indicador se apaga tras un error
- **WHEN** la operación falla
- **THEN** «Enviando…» desaparece y la acción vuelve a estar disponible

### Requirement: Campos propios en el diálogo
El diálogo SHALL admitir campos propios de la acción, declarados por la pantalla y mostrados entre la consecuencia y el motivo, y SHALL impedir la confirmación mientras la pantalla indique que esos campos no son válidos.

#### Scenario: Campos propios visibles
- **WHEN** la acción define campos propios, como la acción y la fecha de fin al resolver un reporte
- **THEN** aparecen entre la consecuencia y el motivo y se enlazan al estado de la pantalla que los declaró

#### Scenario: Campos propios inválidos
- **WHEN** la pantalla indica que los campos propios no son válidos
- **THEN** el botón de la acción queda deshabilitado hasta que lo sean

### Requirement: Accesibilidad y foco del diálogo
El diálogo SHALL ser un modal accesible: nombrado por su título y descrito por la consecuencia, con el foco atrapado y el fondo inerte. SHALL dar el foco inicial al campo del motivo (o a «Cancelar» si no lo tiene, para que Enter no confirme sin querer) y, al cerrarse, devolverlo al control que lo abrió o, si ya no existe, a un destino indicado por la pantalla o al encabezado de la página.

#### Scenario: Foco inicial
- **WHEN** se abre el diálogo
- **THEN** el foco está en el campo del motivo, o en «Cancelar» si el diálogo no tiene campo, de modo que Enter no confirma la acción sin que la persona lo decida

#### Scenario: Foco atrapado
- **WHEN** la persona recorre el diálogo con Tab
- **THEN** el foco permanece dentro del diálogo

#### Scenario: Devolver el foco
- **WHEN** el diálogo se cierra y el control que lo abrió sigue en la página
- **THEN** ese control recibe el foco

#### Scenario: El control ya no existe
- **WHEN** el diálogo se cierra y el control que lo abrió ya no existe porque la acción cambió los botones de la fila o la quitó del listado
- **THEN** el foco va al destino que indicó la pantalla y, si no indicó ninguno, al encabezado de la página

#### Scenario: Nombre y descripción accesibles
- **WHEN** un lector de pantalla recorre el diálogo
- **THEN** lo anuncia con su título como nombre y la consecuencia como descripción

### Requirement: Toast para informar el resultado
La interfaz SHALL informar el resultado de una operación con un toast: el éxito con `role="status"`, que se cierra solo, y el fallo de una acción sin diálogo con `role="alert"`, que se queda hasta que la persona lo cierra. El toast NO SHALL robar el foco ni reemplazar los errores de campo, y SHALL sobrevivir a una navegación.

#### Scenario: Toast de éxito
- **WHEN** una acción tiene éxito
- **THEN** aparece un toast con su mensaje, anunciado como estado, que se cierra solo a los 5 segundos

#### Scenario: Pausa del cierre automático
- **WHEN** el cursor o el foco están sobre un toast de éxito
- **THEN** no se cierra solo hasta que los retire

#### Scenario: Fallo de una acción sin diálogo
- **WHEN** una acción que no tiene diálogo falla
- **THEN** aparece un toast de error, anunciado como alerta, que no se cierra solo

#### Scenario: Cerrar un toast
- **WHEN** la persona elige el botón de cierre de un toast
- **THEN** el toast desaparece

#### Scenario: Varios toasts
- **WHEN** llegan más de tres toasts
- **THEN** se muestran como máximo tres a la vez y el de éxito más antiguo se retira primero

#### Scenario: No mueve el foco
- **WHEN** aparece un toast
- **THEN** el foco permanece donde estaba

#### Scenario: Sobrevive a una navegación
- **WHEN** una acción navega a otra pantalla justo después de informar su resultado
- **THEN** el toast sigue visible en la pantalla nueva

#### Scenario: Pantallas fuera del layout
- **WHEN** la acción ocurre en una pantalla administrativa o de autenticación, que no usan la cabecera global
- **THEN** el toast también aparece

#### Scenario: El contenedor siempre existe
- **WHEN** no hay ningún toast
- **THEN** el contenedor sigue en la página, vacío, para que el primer mensaje se anuncie a los lectores de pantalla

### Requirement: Qué informa el toast y qué se queda en la pantalla
El resultado de una operación SHALL informarse con un toast y no con un mensaje fijo de la página. SHALL quedarse en la pantalla el error de carga de un listado, los estados de carga, los errores de campo, el contenido persistente y los mensajes que explican por qué la persona está allí o que traen instrucciones que debe poder releer.

#### Scenario: Resultado de una acción
- **WHEN** una operación sobre un registro termina
- **THEN** su resultado se informa con un toast y la pantalla no deja un mensaje fijo

#### Scenario: Error de carga de un listado
- **WHEN** falla la carga de un listado
- **THEN** el error se muestra en la pantalla, junto al listado, y no en un toast

#### Scenario: Acción reversible sin consecuencias
- **WHEN** la persona marca un aviso como leído
- **THEN** la acción se ejecuta con un clic directo, sin abrir un diálogo

#### Scenario: Mensajes que explican o instruyen
- **WHEN** una pantalla explica por qué la persona está en ella, como el aviso de sesión vencida, o trae instrucciones que debe releer
- **THEN** el mensaje permanece en la pantalla y no se convierte en un toast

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
