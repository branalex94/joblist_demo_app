# user-auth Specification

## Purpose

Define la gestión segura de cuentas y sesiones para que personas y empresas puedan acceder a las funciones de la bolsa de trabajo según su estado y verificación.

## Requirements

### Requirement: Registro de cuenta
El sistema SHALL permitir registrar una cuenta con nombre, teléfono y credenciales, y SHALL validar que el teléfono no esté asociado a otra cuenta activa.

#### Scenario: Registro válido
- **WHEN** una persona envía datos válidos y un teléfono disponible
- **THEN** el sistema crea una cuenta pendiente de verificación y confirma el registro sin exponer credenciales

### Requirement: Verificación de teléfono
El sistema SHALL verificar la posesión del teléfono mediante un código de un solo uso, con expiración y límites de intentos y reenvíos.

#### Scenario: Código correcto vigente
- **WHEN** la persona envía el código vigente asociado a su registro
- **THEN** el sistema marca el teléfono como verificado

#### Scenario: Código inválido o expirado
- **WHEN** el código no coincide, expiró o se excedió el límite de intentos
- **THEN** el sistema rechaza la verificación sin revelar información que facilite enumerar cuentas

### Requirement: Inicio, renovación y cierre de sesión
El sistema SHALL autenticar credenciales válidas, emitir credenciales de sesión de duración limitada, permitir su renovación y revocarlas al cerrar sesión. La duración depende de los roles que la cuenta tenga al iniciar y al renovar la sesión: las cuentas privilegiadas (`ADMIN` o `MODERATOR`) siguen el requisito de sesión privilegiada; las demás conservan 1 hora para el token de acceso y 7 días para el de renovación.

#### Scenario: Inicio de sesión válido
- **WHEN** una cuenta activa presenta credenciales válidas en `POST /api/auth/login`
- **THEN** el sistema responde `200` con el sobre `ApiResponse` completo y, en `data`, el par de tokens, e inicia la sesión

#### Scenario: Cierre de sesión
- **WHEN** una persona autenticada cierra sesión
- **THEN** el sistema revoca la credencial renovable asociada y deja de aceptarla

#### Scenario: Renovación válida
- **WHEN** un cliente envía `POST /api/auth/refresh` con una credencial renovable vigente de una cuenta activa
- **THEN** el sistema responde `200` con el sobre `ApiResponse` completo y, en `data`, un par de tokens nuevo, y la credencial anterior deja de aceptarse

#### Scenario: Renovación rechazada
- **WHEN** un cliente envía `POST /api/auth/refresh` con una credencial renovable desconocida, revocada, vencida o de una cuenta que ya no está activa
- **THEN** el sistema responde `401` con el sobre de error, `code` `INVALID_REFRESH_TOKEN` y `data` nulo, sin distinguir entre esos casos

#### Scenario: Renovación con cuerpo inválido
- **WHEN** un cliente envía `POST /api/auth/refresh` sin `refreshToken` o con uno vacío o de más de 256 caracteres
- **THEN** el sistema responde `400` con el sobre de error, `code` `VALIDATION_FAILED`, `data` nulo y `details` con `{ field, code, msg }` para `refreshToken`

### Requirement: Estado de cuenta y autorización
El sistema SHALL distinguir cuentas activas, suspendidas e inactivas, y SHALL denegar acceso autenticado a cuentas suspendidas o inactivas.

#### Scenario: Acceso de cuenta suspendida
- **WHEN** una cuenta suspendida intenta iniciar sesión o renovar su sesión
- **THEN** el sistema deniega el acceso

### Requirement: Verificación de empresa
El sistema SHALL permitir registrar información de empresa y solicitar su verificación, y SHALL habilitar acciones exclusivas de empresas verificadas solo después de una decisión administrativa aprobatoria.

#### Scenario: Empresa aprobada
- **WHEN** un administrador aprueba la información de una empresa
- **THEN** el sistema registra el estado verificado y habilita las funciones reservadas a empresas verificadas

#### Scenario: Empresa pendiente o rechazada
- **WHEN** una empresa no está verificada o su verificación fue rechazada
- **THEN** el sistema deniega las funciones reservadas a empresas verificadas

### Requirement: Gestión del perfil de cuenta
El sistema SHALL permitir a una persona autenticada consultar y actualizar solo los datos editables de su propio perfil.

#### Scenario: Actualización de perfil propio
- **WHEN** la persona actualiza campos válidos de su perfil
- **THEN** el sistema guarda los cambios sin alterar teléfono verificado, roles ni estado administrativo

### Requirement: Protección de credenciales y datos de identidad
El sistema SHALL almacenar credenciales mediante hash resistente a ataques de fuerza bruta y SHALL excluir credenciales, documentos y datos de verificación de respuestas públicas y tokens de acceso.

#### Scenario: Consulta pública de perfil
- **WHEN** un cliente consulta información pública de una cuenta
- **THEN** la respuesta no contiene contraseña, documento, dirección exacta ni evidencia de identidad

### Requirement: Canal provisional de entrega de códigos
El sistema SHALL permitir configurar un canal provisional de entrega del código de verificación que lo registre en el log del servicio junto con el teléfono de destino, para que un operador lo entregue manualmente. Este canal MUST seleccionarse de forma explícita y SHALL excluir del log cualquier otra credencial.

#### Scenario: Código emitido con el canal provisional
- **WHEN** el sistema emite un código de verificación y el canal provisional está seleccionado
- **THEN** el log del servicio contiene una línea con un prefijo identificable, el teléfono de destino y el código, a un nivel visible en la configuración de producción

#### Scenario: El log no contiene otras credenciales
- **WHEN** el sistema registra la entrega de un código con el canal provisional
- **THEN** la línea no incluye contraseñas, tokens de sesión ni el hash almacenado del código

#### Scenario: Límites de emisión sin cambios
- **WHEN** se solicitan reenvíos con el canal provisional
- **THEN** se aplican los mismos límites de espera, ventana y vigencia que con cualquier otro canal

### Requirement: Canal de entrega obligatorio al iniciar
El sistema SHALL negarse a iniciar fuera del entorno local cuando no haya un canal de entrega de códigos seleccionado, e indicar en el mensaje de error cómo configurarlo. El sistema MUST NOT elegir el canal provisional por omisión fuera del entorno local.

#### Scenario: Inicio sin canal en un entorno no local
- **WHEN** el servicio inicia con un perfil distinto de `local` y sin canal de entrega seleccionado
- **THEN** el inicio falla con un mensaje que nombra la variable de configuración y los valores admitidos

#### Scenario: Inicio con el canal provisional en un entorno no local
- **WHEN** el servicio inicia con un perfil distinto de `local` y el canal provisional seleccionado de forma explícita
- **THEN** el servicio inicia y registra una advertencia indicando que los códigos se escriben en el log y no se entregan automáticamente al usuario

#### Scenario: Valor de canal no reconocido
- **WHEN** el servicio inicia con un valor de canal que no está soportado
- **THEN** el inicio falla con un mensaje que lista los valores admitidos

#### Scenario: Entorno local
- **WHEN** el servicio inicia con el perfil `local` sin seleccionar canal
- **THEN** el servicio usa el canal provisional, sin requerir configuración adicional

### Requirement: Recuperación de contraseña por código
El sistema SHALL permitir fijar una nueva contraseña a quien demuestre posesión de su teléfono con un código de un solo uso de 6 dígitos, SHALL responder a la solicitud de código sin revelar si la cuenta existe, y SHALL cerrar todas las sesiones de la cuenta al confirmar el cambio. Este requisito rige también el primer ingreso de una cuenta administrativa creada con contraseña inutilizable.

#### Scenario: Solicitud de código
- **WHEN** un cliente envía `POST /api/auth/recovery` con un teléfono de formato válido, exista o no una cuenta con ese teléfono, o se haya alcanzado el límite de envíos
- **THEN** el sistema responde `200` con el sobre `ApiResponse` completo (`data` nulo, `code` `OK`, `msg`, `details` vacío, `timestamp` y `path`) y el cuerpo es el mismo en todos esos casos

#### Scenario: Solicitud con teléfono de formato inválido
- **WHEN** un cliente envía `POST /api/auth/recovery` con un teléfono que no cumple el formato
- **THEN** el sistema responde `400` con el sobre de error, `code` `VALIDATION_FAILED`, `data` nulo y `details` con `{ field, code, msg }` para `phone`

#### Scenario: Confirmación válida
- **WHEN** un cliente envía `POST /api/auth/recovery/confirm` con el teléfono, el código vigente y una nueva contraseña de 12 a 72 caracteres
- **THEN** el sistema responde `200` con el sobre `ApiResponse` completo y `data` nulo, guarda la nueva contraseña, deja de aceptar el código y revoca todas las sesiones de la cuenta

#### Scenario: Código inválido, vencido o agotado
- **WHEN** el código no coincide, venció, se superaron los 5 intentos o no existe una cuenta con ese teléfono
- **THEN** el sistema responde `400` con el sobre de error, `code` `VERIFICATION_CODE_INVALID` y `data` nulo, sin distinguir entre esos casos

#### Scenario: Confirmación con datos de formato inválido
- **WHEN** el teléfono, el código (no son 6 dígitos) o la nueva contraseña (fuera de 12 a 72 caracteres) no cumplen el formato
- **THEN** el sistema responde `400` con el sobre de error, `code` `VALIDATION_FAILED`, `data` nulo y `details` con `{ field, code, msg }` por cada campo inválido

#### Scenario: Primer ingreso de un administrador
- **WHEN** una cuenta administrativa creada con contraseña inutilizable completa la recuperación con el código que le entregó el operador
- **THEN** la cuenta queda con la contraseña elegida y puede iniciar sesión con ella

### Requirement: Solicitud de recuperación en la interfaz
La interfaz SHALL ofrecer en el inicio de sesión el acceso "¿Olvidaste tu contraseña?" a una pantalla pública de solicitud (`/recovery`) que reciba el teléfono, valide su formato antes de enviarlo y muestre siempre el mismo mensaje genérico, sin afirmar que un código fue enviado ni distinguir entre cuentas existentes y no existentes. La pantalla SHALL estar disponible solo para visitantes sin sesión.

#### Scenario: Acceso desde el inicio de sesión
- **WHEN** una persona sin sesión abre el inicio de sesión
- **THEN** ve el enlace "¿Olvidaste tu contraseña?" que lleva a `/recovery`

#### Scenario: Solicitud enviada
- **WHEN** la persona envía un teléfono de formato válido y la solicitud responde `200`
- **THEN** la interfaz muestra el mensaje genérico, ofrece continuar a la confirmación con el teléfono ya cargado y no revela si la cuenta existe

#### Scenario: Teléfono inválido
- **WHEN** la persona intenta enviar un teléfono que no cumple el formato
- **THEN** la interfaz marca el campo, no llama al servicio y no cambia de pantalla

#### Scenario: Solicitud en curso o con error
- **WHEN** la solicitud está en curso o falla
- **THEN** la interfaz deshabilita el campo y la acción con un estado de carga contextual mientras dura, y ante un error muestra el mensaje del servicio sin bloquear la pantalla

#### Scenario: Ya tengo un código
- **WHEN** la persona elige "Ya tengo un código" en la solicitud
- **THEN** la interfaz lleva a `/recovery/confirm` sin enviar ninguna solicitud

#### Scenario: Visitante con sesión
- **WHEN** una persona con sesión abre `/recovery` o `/recovery/confirm`
- **THEN** la interfaz la redirige a la lista pública de ofertas (`/offers`), igual que con el inicio de sesión y el registro

### Requirement: Confirmación de recuperación en la interfaz
La interfaz SHALL ofrecer una pantalla pública de confirmación (`/recovery/confirm`) con teléfono, código de 6 dígitos, nueva contraseña de 12 a 72 caracteres y su confirmación, que SHALL poder abrirse directamente sin haber pasado por la solicitud. El teléfono SHALL ser siempre editable, SHALL cargarse al venir de la solicitud y NO SHALL viajar en la URL.

#### Scenario: Llegada desde la solicitud
- **WHEN** la persona continúa desde la solicitud
- **THEN** la confirmación muestra el teléfono ya cargado y editable

#### Scenario: Entrada directa con el código en la mano
- **WHEN** la persona abre `/recovery/confirm` directamente, por ejemplo después de que un operador le entregó el código
- **THEN** la confirmación muestra el teléfono vacío y editable, y permite completar el cambio sin solicitar otro código

#### Scenario: Validaciones antes de enviar
- **WHEN** el teléfono no cumple el formato, el código no son 6 dígitos, la contraseña no tiene de 12 a 72 caracteres o la confirmación no coincide
- **THEN** la interfaz marca cada campo inválido y no llama al servicio

#### Scenario: Confirmación exitosa
- **WHEN** la confirmación responde `200`
- **THEN** la interfaz lleva al inicio de sesión con un mensaje de éxito que indica que la contraseña cambió y que se cerraron las sesiones en todos los dispositivos

#### Scenario: Código inválido o vencido
- **WHEN** la confirmación responde `400` con `VERIFICATION_CODE_INVALID`
- **THEN** la interfaz muestra que el código es inválido o venció, conserva el teléfono y la nueva contraseña escritos, y ofrece pedir otro código

#### Scenario: Reenvío con espera
- **WHEN** la persona pide otro código desde la confirmación
- **THEN** la interfaz envía la solicitud de recuperación con el teléfono del formulario, muestra el mismo mensaje genérico y deshabilita el reenvío durante 60 segundos con una cuenta regresiva visible

#### Scenario: Operación en curso o error
- **WHEN** una operación de la confirmación está en curso o falla
- **THEN** la interfaz deshabilita los campos y acciones afectados con un estado de carga contextual, y ante un error muestra su mensaje sin bloquear la pantalla

### Requirement: Mensaje de éxito en el inicio de sesión
El inicio de sesión SHALL mostrar el mensaje de éxito de la recuperación cuando se llegó desde ella, y SHALL NOT mostrarlo en ninguna otra visita.

#### Scenario: Llegada desde una recuperación exitosa
- **WHEN** la persona llega al inicio de sesión desde una confirmación exitosa
- **THEN** la interfaz muestra el mensaje de éxito sobre el formulario con `role="status"`

#### Scenario: Visita normal
- **WHEN** la persona abre el inicio de sesión por cualquier otro camino
- **THEN** la interfaz no muestra ese mensaje

### Requirement: Destino por defecto de la interfaz
La interfaz SHALL usar la página de inicio (`/`) como destino por defecto: tras un inicio de sesión sin ruta de origen, y cuando redirige a una persona fuera de una pantalla que no puede usar.

#### Scenario: Inicio de sesión sin ruta de origen
- **WHEN** la persona inicia sesión sin haber sido enviada desde una ruta protegida
- **THEN** la interfaz la lleva a `/`

#### Scenario: Inicio de sesión con ruta de origen
- **WHEN** la persona fue enviada al inicio de sesión desde una ruta protegida
- **THEN** la interfaz la devuelve a esa ruta tras iniciar sesión

#### Scenario: Persona con sesión en una pantalla de invitados
- **WHEN** una persona con sesión abre el inicio de sesión, el registro o la recuperación de contraseña
- **THEN** la interfaz la redirige a `/`

#### Scenario: Persona sin permiso de administración
- **WHEN** una persona sin rol administrativo, o cuya sesión no puede verificarse, abre una ruta de administración
- **THEN** la interfaz la redirige a `/`

#### Scenario: Ruta inexistente
- **WHEN** una persona abre una ruta que no existe
- **THEN** la interfaz la redirige a `/`

### Requirement: Cierre de sesión en la interfaz
La interfaz SHALL ofrecer la acción "Cerrar sesión" a toda persona autenticada, en la cabecera de navegación global y en la cabecera de las pantallas administrativas, y NO SHALL mostrarla a quien no tiene sesión. Al ejecutarla, la interfaz SHALL solicitar la revocación de la credencial renovable, eliminar la sesión local y llevar a la persona a la pantalla por defecto (`/`), aunque la revocación falle.

#### Scenario: Acción visible con sesión
- **WHEN** una persona autenticada abre una pantalla que ofrece la acción
- **THEN** la interfaz muestra "Cerrar sesión"

#### Scenario: Acción oculta sin sesión
- **WHEN** una persona sin sesión abre una pantalla que ofrece la acción
- **THEN** la interfaz no muestra "Cerrar sesión"

#### Scenario: Cierre exitoso
- **WHEN** la persona activa "Cerrar sesión" y el servidor revoca la credencial
- **THEN** la interfaz elimina la sesión local y la lleva a `/`, donde ve el dashboard público

#### Scenario: Falla la revocación
- **WHEN** la persona activa "Cerrar sesión" y el servidor no responde o devuelve un error
- **THEN** la interfaz elimina igualmente la sesión local y la lleva a `/`

#### Scenario: Cierre en curso
- **WHEN** la persona activa "Cerrar sesión" mientras ya hay un cierre en curso
- **THEN** la interfaz no envía una segunda solicitud

#### Scenario: Pantallas protegidas tras cerrar sesión
- **WHEN** la persona intenta volver a una ruta protegida después de cerrar sesión
- **THEN** la interfaz la envía al inicio de sesión

### Requirement: Sesión de cuentas privilegiadas
El sistema SHALL limitar la sesión de una cuenta con rol `ADMIN` o `MODERATOR` con tres valores configurables: una inactividad máxima (por defecto 15 minutos), una duración absoluta desde el inicio de sesión (por defecto 8 horas) y una vigencia corta del token de acceso (por defecto 5 minutos). Los tres valores SHALL ser los mismos para ambos roles.

#### Scenario: Token de acceso corto
- **WHEN** una cuenta privilegiada inicia sesión o renueva su sesión
- **THEN** el token de acceso emitido vence en 5 minutos y la credencial renovable vence a los 15 minutos de su emisión

#### Scenario: Sesión activa se mantiene
- **WHEN** una cuenta privilegiada renueva su sesión antes de cumplir 15 minutos sin renovarla y sin superar las 8 horas desde su inicio de sesión
- **THEN** el sistema emite un par de tokens nuevo y la credencial renovable nueva vence 15 minutos después de su emisión

#### Scenario: Inactividad máxima superada
- **WHEN** una cuenta privilegiada intenta renovar su sesión después de 15 minutos sin haberla renovado
- **THEN** el sistema responde `401` con el sobre de error, `code` `INVALID_REFRESH_TOKEN` y `data` nulo, sin emitir tokens

#### Scenario: Tope absoluto superado
- **WHEN** una cuenta privilegiada con actividad continua intenta renovar su sesión cuando pasaron 8 horas desde su inicio de sesión
- **THEN** el sistema responde `401` con el sobre de error, `code` `INVALID_REFRESH_TOKEN` y `data` nulo, sin emitir tokens

#### Scenario: El tope no se reinicia al renovar
- **WHEN** una cuenta privilegiada renueva su sesión varias veces seguidas
- **THEN** cada credencial renovable nueva conserva el instante de inicio de la sesión original y el tope absoluto se mide siempre desde él

#### Scenario: La credencial renovable no excede el tope
- **WHEN** a una cuenta privilegiada le quedan menos de 15 minutos para cumplir el tope absoluto y renueva su sesión
- **THEN** la credencial renovable nueva vence en el instante en que se cumple el tope, no 15 minutos después

#### Scenario: Cuenta ascendida con una sesión de usuario común
- **WHEN** una cuenta que inició sesión sin rol privilegiado recibe un rol privilegiado y renueva su sesión con una credencial de más de 15 minutos de antigüedad
- **THEN** el sistema responde `401` con el sobre de error, `code` `INVALID_REFRESH_TOKEN` y `data` nulo

#### Scenario: Cuentas no privilegiadas sin cambios
- **WHEN** una cuenta sin rol privilegiado inicia o renueva su sesión
- **THEN** el token de acceso vence en 1 hora, la credencial renovable vence a los 7 días y la sesión no tiene tope absoluto

#### Scenario: Sesiones anteriores al cambio
- **WHEN** una cuenta privilegiada renueva una sesión iniciada antes de que existiera el tope absoluto
- **THEN** el sistema toma la fecha de creación de esa credencial como inicio de la sesión

### Requirement: Configuración de la sesión privilegiada
El sistema SHALL tomar la inactividad máxima, la duración absoluta y la vigencia del token de acceso de las cuentas privilegiadas de la configuración del servicio, y SHALL negarse a iniciar cuando los valores no sean coherentes.

#### Scenario: Valores por defecto
- **WHEN** el servicio inicia sin configurar los valores de sesión privilegiada
- **THEN** usa 15 minutos de inactividad, 8 horas de duración absoluta y 5 minutos de vigencia del token de acceso

#### Scenario: Valores incoherentes
- **WHEN** el servicio inicia con un valor de sesión privilegiada que no es positivo, con una inactividad menor o igual a la vigencia del token de acceso, o con una duración absoluta menor que la inactividad
- **THEN** el inicio falla con un mensaje que nombra las propiedades afectadas

### Requirement: Roles administrativos desde la cuenta actual
El sistema SHALL decidir el acceso a las rutas `/api/admin/**` con los roles que la cuenta tiene en el momento de la petición y NO SHALL usar los roles incluidos en el token de acceso, de modo que quitar o cambiar un rol surta efecto en la siguiente petición.

#### Scenario: Rol retirado
- **WHEN** una cuenta con un token de acceso vigente que declara `ADMIN` pierde ese rol y pide una ruta `/api/admin/**`
- **THEN** el sistema responde `403` con el sobre de error, `code` `ACCESS_DENIED` y `data` nulo

#### Scenario: Rol otorgado
- **WHEN** una cuenta recibe el rol `MODERATOR` y pide una ruta `/api/admin/**` con un token de acceso emitido antes del cambio
- **THEN** el sistema atiende la petición según los roles actuales de la cuenta

#### Scenario: Cuenta sin rol administrativo
- **WHEN** una cuenta sin `ADMIN` ni `MODERATOR` pide una ruta `/api/admin/**`
- **THEN** el sistema responde `403` con el sobre de error, `code` `ACCESS_DENIED` y `data` nulo

#### Scenario: Sin sesión válida
- **WHEN** un cliente pide una ruta `/api/admin/**` sin token de acceso, con uno vencido o de una cuenta que no está activa
- **THEN** el sistema responde `401` con el sobre de error, `code` `UNAUTHENTICATED` y `data` nulo

### Requirement: Sesión vencida en la interfaz
La interfaz SHALL, cuando el servidor rechaza la renovación de una sesión que existía, eliminar la sesión local, llevar a la persona al inicio de sesión conservando la ruta a la que intentaba entrar y mostrar un mensaje que indique que la sesión venció. NO SHALL mostrar ese mensaje a quien no tenía sesión ni en otras visitas al inicio de sesión.

#### Scenario: Vence durante el uso
- **WHEN** una petición recibe `401`, la interfaz intenta renovar la sesión y el servidor la rechaza
- **THEN** la interfaz elimina la sesión local, lleva al inicio de sesión con la ruta actual como ruta de origen y muestra el mensaje de sesión vencida con `role="status"`

#### Scenario: Vence con la página abierta sin actividad
- **WHEN** la persona vuelve a usar una pantalla abierta cuya sesión venció por inactividad y la siguiente petición es rechazada
- **THEN** la interfaz actúa igual que en un vencimiento durante el uso

#### Scenario: Restauración al recargar
- **WHEN** la persona recarga la página y el servidor rechaza la renovación de la credencial guardada
- **THEN** la interfaz elimina la sesión local y, al llegar al inicio de sesión, muestra el mensaje de sesión vencida

#### Scenario: Reingreso
- **WHEN** la persona inicia sesión de nuevo tras el vencimiento
- **THEN** la interfaz la lleva a la ruta de origen conservada

#### Scenario: Visitante sin sesión
- **WHEN** una persona sin sesión recibe `401` en una petición
- **THEN** la interfaz no muestra el mensaje de sesión vencida

#### Scenario: Visita normal al inicio de sesión
- **WHEN** la persona abre el inicio de sesión por cualquier otro camino
- **THEN** la interfaz no muestra el mensaje de sesión vencida

### Requirement: Solicitante en la solicitud de verificación
La respuesta de una solicitud de verificación de empresa SHALL incluir `requesterName`, el nombre completo de la cuenta solicitante. NO SHALL incluir el teléfono ni otro dato de contacto de la cuenta. Toda ruta que devuelve la solicitud (`GET` y `POST /api/me/company-verification`, `GET /api/admin/company-verifications/pending` y `PATCH /api/admin/company-verifications/{id}`) SHALL usar la misma forma.

#### Scenario: Cola de pendientes con solicitante
- **WHEN** un moderador o administrador consulta `GET /api/admin/company-verifications/pending`
- **THEN** responde `200` con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío) y `data` es una página `{ content, page: { size, number, totalElements, totalPages } }` ordenada por `submittedAt` ascendente con `id` de desempate, y cada elemento incluye `id`, `accountId`, `requesterName`, `companyName`, `taxId`, `checkDigit`, `status`, `reviewReason`, `submittedAt`, `reviewedAt` y `reviewedBy`

#### Scenario: Sin datos de contacto del solicitante
- **WHEN** se devuelve cualquier solicitud de verificación
- **THEN** el cuerpo no contiene el teléfono de la cuenta solicitante

#### Scenario: Misma forma al crear y al consultar
- **WHEN** una cuenta crea su solicitud con `POST /api/me/company-verification` y luego la consulta con `GET /api/me/company-verification`
- **THEN** el `201` y el `200` devuelven en `data` los mismos campos, incluido `requesterName` con el nombre de esa cuenta

#### Scenario: Cola sin sesión o sin permiso
- **WHEN** `GET /api/admin/company-verifications/pending` se llama sin sesión válida o con una cuenta sin rol `MODERATOR` ni `ADMIN`
- **THEN** responde `401` con `code` `UNAUTHENTICATED`, o `403` con `code` `ACCESS_DENIED`, con `data` `null`

#### Scenario: Orden de cola inválido
- **WHEN** `GET /api/admin/company-verifications/pending` recibe un `sort` fuera de `submittedAt` o `id`
- **THEN** responde `400` con `code` `INVALID_PARAMETER` y `data` `null`

### Requirement: Revisión de verificación de empresa en la interfaz
La interfaz SHALL ofrecer la página `/admin/company-verifications`, accesible solo a cuentas administrativas, con las solicitudes pendientes de la más antigua a la más reciente. Cada solicitud SHALL mostrar empresa, NIT o RUT con su dígito de verificación (`número-dígito`), nombre del solicitante y fecha de solicitud, y SHALL permitir aprobar o rechazar en el diálogo de acción, que indica que el motivo es opcional al aprobar y obligatorio al rechazar. El resultado SHALL informarse con un toast. La tarjeta NO SHALL tener un campo de motivo.

#### Scenario: Listado de pendientes
- **WHEN** un moderador o administrador abre `/admin/company-verifications`
- **THEN** la interfaz muestra cada solicitud pendiente con empresa, NIT o RUT como `número-dígito`, solicitante y fecha, sin teléfono y sin ningún campo de motivo en la tarjeta

#### Scenario: Sin solicitudes pendientes
- **WHEN** no hay solicitudes pendientes
- **THEN** la interfaz muestra «No hay solicitudes de verificación pendientes.»

#### Scenario: Abrir el diálogo de la decisión
- **WHEN** la persona elige «Aprobar» o «Rechazar» en la solicitud de la empresa «Almacén Sur»
- **THEN** se abre el diálogo de acción con el título «Aprobar a Almacén Sur» o «Rechazar la solicitud de Almacén Sur», la consecuencia en una línea, el campo del motivo («Motivo (opcional)» al aprobar, «Motivo del rechazo» al rechazar), «Cancelar» y el botón de la acción

#### Scenario: Aprobar sin motivo
- **WHEN** la persona aprueba una solicitud sin escribir motivo
- **THEN** la interfaz envía `PATCH /api/admin/company-verifications/{id}` con `approved` `true` y sin motivo, el servidor responde `200` con la solicitud en estado `VERIFIED`, el solicitante recibe el rol `EMPLOYER`, el diálogo se cierra, la solicitud sale de la lista y se muestra el toast «Se aprobó a Almacén Sur.»

#### Scenario: Aprobar con motivo
- **WHEN** la persona aprueba una solicitud escribiendo un motivo
- **THEN** la interfaz envía el motivo recortado junto con `approved` `true` y retira la solicitud de la lista

#### Scenario: Rechazar con motivo
- **WHEN** la persona rechaza una solicitud escribiendo un motivo
- **THEN** la interfaz envía `approved` `false` con el motivo, el servidor responde `200` con la solicitud en estado `REJECTED` y el motivo en `reviewReason`, el diálogo se cierra, la interfaz retira la solicitud de la lista y muestra el toast «Se rechazó la solicitud de Almacén Sur.»

#### Scenario: Rechazar sin motivo
- **WHEN** la persona confirma el rechazo con el motivo vacío o solo espacios
- **THEN** la interfaz no envía la solicitud y bajo el campo del motivo del diálogo aparece «Escribe el motivo del rechazo.», con el campo marcado como inválido y con el foco; el aviso desaparece cuando la persona escribe un motivo

#### Scenario: Máximo del motivo
- **WHEN** la persona escribe el motivo de una decisión
- **THEN** el campo no admite más de 500 caracteres y un contador indica cuántos quedan

#### Scenario: Rechazo sin motivo rechazado por el servidor
- **WHEN** `PATCH /api/admin/company-verifications/{id}` recibe `approved` `false` sin motivo
- **THEN** responde `400` con `code` `REJECTION_REASON_REQUIRED` y `data` `null`

#### Scenario: Solicitud ya revisada
- **WHEN** la persona confirma una decisión sobre una solicitud que otro revisor ya resolvió y el servidor responde `409` con `code` `VERIFICATION_REQUEST_NOT_PENDING` o `404` con `VERIFICATION_REQUEST_NOT_FOUND`
- **THEN** el diálogo se cierra, la interfaz retira la solicitud de la lista y muestra el toast «La solicitud ya no está pendiente.»

#### Scenario: Solicitud inexistente
- **WHEN** `PATCH /api/admin/company-verifications/{id}` recibe un `id` que no existe
- **THEN** el servidor responde `404` con `code` `VERIFICATION_REQUEST_NOT_FOUND` y `data` `null`

#### Scenario: Decisión en curso
- **WHEN** hay una decisión en curso sobre una solicitud
- **THEN** el diálogo muestra «Enviando…», deshabilita sus botones, no se puede cerrar y no envía una segunda decisión, y apaga el indicador cuando termina, también si falla

#### Scenario: Falla la carga o la decisión
- **WHEN** la carga de pendientes falla, o el envío de una decisión falla por un error distinto de los anteriores
- **THEN** si falla la carga, la interfaz muestra el error en la pantalla, junto al listado, conserva la lista y permite reintentar, sin usar un toast
- **AND** si falla la decisión, el diálogo sigue abierto con el mensaje junto a sus botones y el motivo escrito, y permite reintentar

#### Scenario: Acceso sin rol administrativo
- **WHEN** una persona sin rol administrativo, o sin sesión, abre `/admin/company-verifications`
- **THEN** la interfaz envía a la persona sin sesión a `/login` y a la que no tiene rol administrativo a `/offers`

### Requirement: Enlace a la verificación de empresas en la navegación administrativa
Cada página administrativa SHALL incluir en su encabezado un enlace «Verificación de empresas» a `/admin/company-verifications`.

#### Scenario: Enlace visible
- **WHEN** una persona abre cualquiera de las páginas administrativas (ofertas, reportes, usuarios, categorías o verificación de empresas)
- **THEN** el encabezado muestra el enlace «Verificación de empresas» y al activarlo la interfaz abre `/admin/company-verifications`

### Requirement: Acceso a la sección administrativa desde la interfaz
La interfaz SHALL mostrar el enlace «Moderación», que lleva a `/admin/offers`, en la cabecera de navegación global solo a una persona con sesión cuyos roles, leídos de `GET /api/me`, incluyan `ADMIN` o `MODERATOR`. La interfaz NO SHALL mostrarlo en ningún otro caso. El control de acceso a las rutas administrativas SHALL seguir a cargo del servidor y de la protección de rutas.

#### Scenario: Enlace para administrador o moderador
- **WHEN** una persona con rol `ADMIN` o `MODERATOR` abre una pantalla con la cabecera de navegación global
- **THEN** la cabecera muestra «Moderación» y al activarlo la interfaz abre `/admin/offers`

#### Scenario: Sin enlace para otros roles
- **WHEN** una persona cuyos roles no incluyen `ADMIN` ni `MODERATOR` (por ejemplo `USER` o `EMPLOYER`) abre una pantalla con la cabecera de navegación global
- **THEN** la cabecera no muestra «Moderación»

#### Scenario: Sin enlace sin sesión
- **WHEN** una persona sin sesión abre una pantalla con la cabecera de navegación global
- **THEN** la cabecera no muestra «Moderación» y la interfaz no consulta `GET /api/me`

#### Scenario: Falla la consulta del perfil
- **WHEN** `GET /api/me` falla al decidir si mostrar el enlace
- **THEN** la cabecera no muestra «Moderación» y el resto de la página funciona con normalidad

#### Scenario: Cabecera administrativa sin cambios en el destino del login
- **WHEN** una persona con rol administrativo inicia sesión
- **THEN** la interfaz la lleva a `/`, desde donde puede entrar a la sección con «Moderación»

### Requirement: Identificador tributario con dígito de verificación
La solicitud de verificación de empresa SHALL identificar a la empresa con un NIT o un RUT, que se aceptan por igual, en dos campos separados: `taxId`, el número sin dígito de verificación, y `checkDigit`, el dígito de verificación. `taxId` SHALL contener solo dígitos, de 5 a 15. `checkDigit` SHALL ser un único dígito. El servidor NO SHALL aceptar puntos, guiones ni espacios dentro de `taxId`. Toda ruta que devuelve la solicitud SHALL incluir `taxId` y `checkDigit` con la misma forma.

#### Scenario: Solicitud con número y dígito separados
- **WHEN** una cuenta habilitada envía `POST /api/me/company-verification` con `companyName`, `taxId` `900123456` y `checkDigit` `7`
- **THEN** responde `201` con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío) y `data` es la solicitud en estado `PENDING` con `taxId` `900123456` y `checkDigit` `7`

#### Scenario: Misma forma al consultar
- **WHEN** la cuenta consulta `GET /api/me/company-verification`
- **THEN** responde `200` con `data` que incluye los mismos `taxId` y `checkDigit`

#### Scenario: Número con separadores
- **WHEN** `POST /api/me/company-verification` recibe un `taxId` con puntos, guiones, espacios o letras, o con menos de 5 o más de 15 dígitos
- **THEN** responde `400` con `code` `VALIDATION_FAILED`, `data` `null` y un elemento en `details` con `field` `taxId`

#### Scenario: Dígito de verificación inválido
- **WHEN** `POST /api/me/company-verification` recibe un `checkDigit` ausente, vacío, con más de un carácter o que no es un dígito
- **THEN** responde `400` con `code` `VALIDATION_FAILED`, `data` `null` y un elemento en `details` con `field` `checkDigit`

#### Scenario: Reenvío tras un rechazo
- **WHEN** una cuenta con una solicitud `REJECTED` envía de nuevo `POST /api/me/company-verification` con `taxId` y `checkDigit` válidos
- **THEN** responde `201` con la solicitud en estado `PENDING` y los nuevos `taxId` y `checkDigit`

#### Scenario: Solicitud ya activa
- **WHEN** una cuenta con una solicitud `PENDING` o `VERIFIED` envía `POST /api/me/company-verification`
- **THEN** responde `409` con `code` `VERIFICATION_REQUEST_ACTIVE` y `data` `null`

#### Scenario: Sin sesión o cuenta no habilitada
- **WHEN** `POST /api/me/company-verification` se llama sin sesión válida, o con una cuenta inactiva o sin teléfono verificado
- **THEN** responde `401` con `code` `UNAUTHENTICATED`, o `403` con `code` `VERIFIED_ACCOUNT_REQUIRED`, con `data` `null`

### Requirement: Captura del NIT o RUT en la interfaz
El formulario de verificación de empresa SHALL pedir el identificador bajo la etiqueta «NIT o RUT», con un campo para el número y otro, más corto, para el dígito de verificación. Cuando la persona escribe o pega en el campo del número un valor con el formato `número-dígito`, con o sin puntos de miles, la interfaz SHALL separar el dígito en el campo de dígito de verificación y dejar en el campo del número solo los dígitos. La interfaz SHALL mostrar el identificador de una solicitud como `número-dígito`.

#### Scenario: Pegar el identificador completo
- **WHEN** la persona pega `900.123.456-7` en el campo del número
- **THEN** el campo del número queda con `900123456` y el campo de dígito de verificación con `7`

#### Scenario: Escribir número y dígito por separado
- **WHEN** la persona escribe `900123456` en el campo del número y `7` en el de dígito de verificación y envía el formulario
- **THEN** la interfaz envía `taxId` `900123456` y `checkDigit` `7`

#### Scenario: Valores inválidos
- **WHEN** el campo del número queda con letras o con menos de 5 dígitos, o el de dígito de verificación queda vacío o con algo distinto de un dígito
- **THEN** la interfaz marca el campo, muestra un aviso junto a él y no envía la solicitud

#### Scenario: Solicitud rechazada precarga el formulario
- **WHEN** la persona abre la verificación con una solicitud `REJECTED`
- **THEN** el formulario aparece con el nombre de la empresa, el número y el dígito de verificación de esa solicitud

#### Scenario: Estado de la solicitud
- **WHEN** la persona tiene una solicitud
- **THEN** la interfaz muestra «NIT o RUT: 900123456-7»

### Requirement: Revocación de la verificación de una empresa
El sistema SHALL permitir a un moderador o administrador revocar una verificación de empresa vigente mediante `PATCH /admin/company-verifications/{id}/revocation` con un motivo obligatorio. La verificación SHALL pasar a `REVOKED` y la cuenta SHALL perder el rol `EMPLOYER` en la misma transacción.

#### Scenario: Revocar una verificación vigente
- **WHEN** un moderador envía `PATCH /admin/company-verifications/{id}/revocation` con un motivo sobre una verificación `VERIFIED`
- **THEN** responde 200 con el sobre `ApiResponse` completo (`code` `OK`, `details` vacío, `timestamp` y `path`) y `data` con la verificación en `REVOKED`, el motivo en `reviewReason` y quién y cuándo la revocó en `reviewedBy` y `reviewedAt`, y la cuenta ya no tiene el rol `EMPLOYER`

#### Scenario: Los roles se leen de la cuenta
- **WHEN** la empresa revocada envía `GET /me` o intenta publicar una oferta `JOB`
- **THEN** `GET /me` ya no incluye `EMPLOYER` y la publicación responde 403 con `code` `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB`, aunque su token de acceso anterior siga vigente

#### Scenario: Se pierde el acceso al contacto de postulantes
- **WHEN** la empresa revocada consulta las postulaciones de una oferta propia
- **THEN** cada postulación trae `contactAvailable` falso y `GET /applications/{id}/contact` responde 403

#### Scenario: Verificación que no está vigente
- **WHEN** se envía `PATCH /admin/company-verifications/{id}/revocation` sobre una verificación `PENDING`, `REJECTED` o `REVOKED`
- **THEN** responde 409 con `code` `VERIFICATION_NOT_REVOCABLE` y `data` null, y nada cambia

#### Scenario: Revocar sin motivo
- **WHEN** se envía `PATCH /admin/company-verifications/{id}/revocation` con el motivo ausente o en blanco
- **THEN** responde 400 con `code` `VALIDATION_FAILED`, `data` null y `details` con `{ field: reason, code, msg }`, y nada cambia

#### Scenario: Verificación inexistente
- **WHEN** se envía `PATCH /admin/company-verifications/{id}/revocation` con un `id` que no existe
- **THEN** responde 404 con `code` `VERIFICATION_REQUEST_NOT_FOUND` y `data` null

#### Scenario: Identificador inválido
- **WHEN** se envía `PATCH /admin/company-verifications/abc/revocation`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Sin permiso
- **WHEN** una persona sin rol administrativo envía `PATCH /admin/company-verifications/{id}/revocation`
- **THEN** responde 403 con `code` `ACCESS_DENIED`, y sin sesión responde 401 con `code` `UNAUTHENTICATED`, ambos con `data` null

#### Scenario: Dos revocaciones a la vez
- **WHEN** dos moderadores revocan la misma verificación al mismo tiempo
- **THEN** una responde 200 y la otra 409 con `VERIFICATION_NOT_REVOCABLE`, y las ofertas se inactivan y el aviso se envía una sola vez

### Requirement: Listado de verificaciones por estado
El sistema SHALL listar las verificaciones de empresa por estado mediante `GET /admin/company-verifications?status=`, con `status` `PENDING` (por defecto), `VERIFIED`, `REJECTED` o `REVOKED`, paginado y de la más antigua a la más reciente.

#### Scenario: Listar las verificadas
- **WHEN** un moderador envía `GET /admin/company-verifications?status=VERIFIED`
- **THEN** responde 200 con el sobre completo y `data` con la página `{ content, page: { size, number, totalElements, totalPages } }` de las verificaciones `VERIFIED`, con el mismo objeto que devuelven las demás consultas y sin teléfonos

#### Scenario: Sin estado
- **WHEN** un moderador envía `GET /admin/company-verifications` sin `status`
- **THEN** responde como `GET /admin/company-verifications/pending`, con las `PENDING`

#### Scenario: Estado desconocido o paginación inválida
- **WHEN** se envía `GET /admin/company-verifications?status=otro` o un `sort` fuera de `submittedAt` e `id`
- **THEN** responde 400 con `code` `INVALID_PARAMETER` y `data` null

#### Scenario: Sin permiso al listar
- **WHEN** una persona sin rol administrativo o sin sesión envía `GET /admin/company-verifications`
- **THEN** responde 403 con `code` `ACCESS_DENIED` o 401 con `code` `UNAUTHENTICATED`, con `data` null

### Requirement: Nueva solicitud tras una revocación
El sistema SHALL permitir a una cuenta con una verificación `REVOKED` enviar una nueva solicitud, que reutiliza su fila y vuelve a `PENDING` sin conservar el motivo ni el revisor de la revocación.

#### Scenario: Reenvío tras una revocación
- **WHEN** una cuenta con una verificación `REVOKED` envía `POST /me/company-verification` con `taxId` y `checkDigit` válidos
- **THEN** responde 201 con la solicitud en estado `PENDING` y los nuevos `taxId` y `checkDigit`

#### Scenario: Nueva aprobación
- **WHEN** un moderador aprueba esa solicitud
- **THEN** la cuenta recupera el rol `EMPLOYER` y la verificación pasa a `VERIFIED`

### Requirement: Revocación en la interfaz de moderación
La página `/admin/company-verifications` SHALL ofrecer un filtro «Pendientes» y «Verificadas». Cada verificación vigente SHALL ofrecer «Revocar verificación», que abre el diálogo de acción con un motivo obligatorio y la consecuencia de la revocación, y cuyo resultado SHALL informarse con un toast. La confirmación NO SHALL ir dentro de la tarjeta.

#### Scenario: Ver las verificadas
- **WHEN** un moderador elige «Verificadas»
- **THEN** la interfaz muestra cada empresa verificada con empresa, NIT o RUT como `número-dígito`, solicitante y fecha de revisión, sin teléfono, sin un campo de motivo y sin las acciones de aprobar ni rechazar

#### Scenario: Sin verificadas
- **WHEN** no hay verificaciones vigentes
- **THEN** la interfaz muestra «No hay empresas verificadas.»

#### Scenario: Confirmación explícita
- **WHEN** la persona elige «Revocar verificación» en la empresa «Almacén Sur»
- **THEN** se abre el diálogo «Revocar la verificación de Almacén Sur», que explica que la empresa perderá el rol de empresa y que sus ofertas de empleo activas quedarán inactivas, con el campo del motivo obligatorio, «Cancelar» y el botón «Revocar» de tono destructivo, y no se envía nada hasta que confirme

#### Scenario: Revocar con motivo
- **WHEN** la persona escribe un motivo en el diálogo y confirma
- **THEN** la interfaz envía `PATCH /api/admin/company-verifications/{id}/revocation` con el motivo recortado y, al recibir 200, cierra el diálogo, retira la empresa de la lista y muestra el toast «Se revocó la verificación de Almacén Sur.»

#### Scenario: Revocar sin motivo
- **WHEN** la persona confirma la revocación con el motivo vacío o solo espacios
- **THEN** la interfaz no envía la solicitud y bajo el campo del motivo del diálogo aparece «Escribe el motivo de la revocación.», con el campo marcado como inválido y con el foco

#### Scenario: Ya no estaba vigente
- **WHEN** el servidor responde 409 `VERIFICATION_NOT_REVOCABLE` o 404 `VERIFICATION_REQUEST_NOT_FOUND`
- **THEN** el diálogo se cierra, la interfaz retira la empresa de la lista y muestra el toast «La verificación ya no estaba vigente.»

#### Scenario: Revocación en curso
- **WHEN** hay una revocación en curso sobre una empresa
- **THEN** el diálogo deshabilita sus botones y no se puede cerrar, apaga el indicador cuando termina, también si falla, y no envía una segunda revocación

#### Scenario: Falla la carga o la revocación
- **WHEN** la carga de las verificadas o la revocación falla por otro error
- **THEN** si falla la carga, la interfaz muestra el error en la pantalla, junto al listado, conserva la lista y permite reintentar, sin usar un toast
- **AND** si falla la revocación, el diálogo sigue abierto con el mensaje junto a sus botones y el motivo escrito, y permite reintentar

### Requirement: Estado revocado en la pantalla de la empresa
La pantalla `/company-verification` SHALL mostrar a una cuenta con una verificación `REVOKED` el estado «Verificación revocada» con el motivo, y SHALL ofrecer volver a solicitarla con el mismo formulario que tras un rechazo.

#### Scenario: Abrir con una verificación revocada
- **WHEN** una persona con una verificación `REVOKED` abre `/company-verification`
- **THEN** ve «Verificación revocada» con el motivo de la revocación y el formulario con el que puede volver a solicitar la verificación

#### Scenario: Volver a solicitarla
- **WHEN** la persona envía el formulario
- **THEN** la interfaz muestra la solicitud en estado «En revisión»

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
