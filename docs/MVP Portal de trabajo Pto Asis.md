Documento de diseño: Bolsa de trabajo Pto Asis

**1 \- Visión del producto**

	Crear una plataforma de ofertas/solicitudes laborales centralizada para eliminar la dependencia de grupos informales de facebook, teniendo como foco la agilización y rapidez en la que personas puedan encontrar con facilidad un trabajo de su aptitud y que contratadores puedan encontrar a personas con facilidad para llenar sus vacantes.

**2 \- Problemas que resuelve**

- Eliminar la informalidad de grupos de facebook  
- Centralizar ecosistema de ofertas laborales o dar una alternativa confiable  
- Proveer métricas para identificar areas de trabajo con posibilidades  
- Facilitar la obtención de oportunidades laborales para los ciudadanos  
- Facilitar la obtención de trabajadores para empresas o pequeños comerciantes

**3 \- Usuarios y roles**

- Usuarios:   
  	\- Pueden publicar ofertas laborales  
  	\- Pueden publicar ofertas de prestación de servicios  
  	\- Pueden contactar a otros

- Administrador:

		\- Puede moderar la plataforma  
		\- Puede revisar publicaciones  
		\- Puede activar/inactivar usuarios  
		\- Puede consultar métricas  
**4 \- Flujo principal**

**Usuarios:**

- Usuario se registra  
- Usuario se verifica  
- Usuario publica

Si empleador:

- Pública oferta de trabajo con las condiciones de trabajo

Si trabajador:

- Solicita en las ofertas publicadas  
- Publica ofertas de prestación de servicios

- Contacta con la otra parte  
- Se cierra la publicación si se reporta la oferta como completada


**Administrador:**

- Revisa publicaciones  
- Acepta publicaciones  
- Rechaza publicaciones

**5 \- Alcance del MVP**

	Alcance limitado a una plataforma donde se puedan conectar trabajadores y empleadores para solventar sus necesidades.

- Contacto por whatsapp  
- Ofertas con cargo/responsabilidades, condiciones, dirección, fecha de publicación, estado y número de contacto  
- Ofertas de prestación de servicios con número de contacto, habilidades ofrecidas, dirección (opcional) y categoría de servicios.

No se incluye en el alcance:

- Chat interno de contacto  
- Plataformas de pago  
- Verificación multifactor  
- Panel administrativo completo

**6 \- Confianza y seguridad**

- Se verifica la confiabilidad de las ofertas  
- Se verifica la identidad del usuario  
- Se verifica la existencia de la empresa  
- Se oculta contacto telefonico si no esta registrado  
- Se oculta direccion si no se esta registrado y verificado  
- Se muestra informacion de contacto si es empresa (informacion de conocimiento publico)  
- Puede publicar empresas certificadas  
- Puede solicitar usuarios registrados  
- Puede reportar publicaciones cualquier usuario registrado  
- Publicacion requiere aprobacion si es usuario nuevo sin mas de 3 publicaciones  
- Al reportar publicacion se verificara en el panel administrativo de reportes  
- La cantidad de reportes para requerir una revision de publicacion sera un umbral configurable de reportes abiertos de usuarios unicos (por defecto 3, variable `APP_MODERATION_OFFER_REPORT_THRESHOLD`); al alcanzarlo la publicacion deja de ser publica hasta que un moderador la revise  
- El administrador puede moderar la plataforma, eliminar publicaciones sospechosas, inactivar usuarios sospechosos, marcar publicaciones inactivas  
- Las cuentas se suspenden marcando como inactivas y deshabilitando el acceso  
- Se puede apelar la suspension solicitando la reactivacion y aportando evidencias o justificantes para validar la apelacion por suspension  
- Se prohiben categorias de ofertas que hagan relación a actividades ilegales o ilícitas, pongan en riesgo al trabajador o no cumplan el marco de la ley colombiana


**7 \- Reglas de publicación**

Cada publicación deberá tener:

- Fecha de publicación  
- Categoría  
- Rango salarial (opcional)  
- Dirección (opcional)  
- Estado (activo, inactivo, vacance cerrada)  
- Contacto whatsapp  
- Descripción  
- Estado de verificación de usuario (empresa, trabajador)

**8 \- Moderación**

**A \- Objetivo**

	Se busca reducir los riesgos para los usuarios de ofertas fraudulentas, robos o falsificación de identidad, mas no garantizar la confiabilidad de las ofertas.

**B \- Estados de publicaciones**

- Activo  
- Inactivo  
- Vacante cerrada  
- Pendiente revisión (Administrador)  
- Aprobada (Administrador)  
- Rechazada (Administrador)

**C \- ¿Quién puede publicar?**

- Cuentas completadas  
- Número de teléfono verificado  
- Cuentas no suspendidas  
- Cuentas que acepten los terminos y condiciones de uso

**D \- Puntos que requieren revisión**

- Publicaciones reportadas  
- Primera publicación de un usuario  
- Publicaciones cambiadas  
- Publicaciones con palabras sensibles  
- Publicaciones donde la categoría “otros” requieran revisión por palabras sensibles  
- Usuarios con reportes acumulados

**C \- Contenido prohibido**

- Estafas o esquemas piramidales.  
- Ofertas inexistentes o deliberadamente engañosas.  
- Solicitudes de dinero para acceder a un empleo.  
- Contenido sexual o explotación.  
- Actividades ilegales.  
- Publicación de información personal de terceros.  
- Suplantación de identidad.  
- Spam.  
- Publicidad no relacionada con empleo.  
- Cualquier contenido que represente un riesgo evidente para usuarios.

**Nota:** La plataforma podrá retirar contenido que incumpla las reglas, incluso si no constituye necesariamente una conducta ilegal. 

**D \- Sistema de reportes**

- Cualquier usuario puede reportar una publicación

Categorías de reportes a publicaciones:

- Oferta sospechosa  
- Información falsa  
- Contenido inapropiado  
- Posible estafa  
- Spam  
- Otro (indicar)

Categorías de reportes a usuarios:

- Suplantación  
- Acoso  
- Comportamiento sospechoso  
- Intento de estafa  
- Otro (indicar)

**E \- Acciones del moderador**

- Aprobar publicaciones  
- Rechazar publicaciones  
- Ocultar publicaciones  
- Restaurar publicaciones  
- Cerrar publicaciones  
- Advertir a usuarios  
- Suspender temporalmente a usuarios  
- Suspender permanentemente a usuarios  
- Resolver/descartar reportes  
- Llevar trazabilidad de los reportes (quien, cuando, por que, etc)

**F \- Reincidencias**

	Si el usuario es reportado numerosas veces, se suspende temporalmente, si vuelve a reincidir, luego de 5 reportes, se suspende permanentemente el usuario.

**G \- Apelaciones**

	El usuario puede apelar a suspensiones de perfil o de publicaciones enviando la información que muestre evidencia de veracidad a la moderación.

**H \- Transparencia**

- El usuario debe conocer por que su publicación fue removida  
- El usuario debe conocer por que su cuenta fue suspendida temporalmente  
- El usuario debe conocer por que su cuenta fue permanentemente


**I \- Seguridad de la información**

No se debe mostrar información sensible como:

- Numero de documento  
- Direccion exacta  
- Informacion sensible  
- Datos utilizados para validacion de identidad

**Nota:** el numero de contacto solo se mostrada una vez el usuario accion el “solicitar” y sera enviado a la empresa verificada.

**9 \- Modelo de datos conceptual**

- **Usuario** publica **Oferta**  
- **Usuario** reporta **Oferta**  
- **Usuario** reporta **Usuario**  
- **Usuario** tiene **Perfil**  
- **Oferta** pertenece a **Usuario**  
- **Oferta** tiene **Categoría**

**Entidades lógicas:**

- User  
- JobOffer  
- JobSeekerProfile  
- Category  
- Report  
- ModerationAction

**10 \- Pantallas necesarias**

- Dashboard “publico”  
- Dashboard usuario registrado  
- Creacion/edicion de usuario  
- Creacion/edicion de oferta  
- Registro  
- Login  
- Panel administrativo de reportes  
- Listado administrativo de ofertas  
- Listado administrativo de usuarios

**11 \- Requisitos funcionales**

**Autenticación y cuentas**

- RF-001 \- Registro de usuario  
  El sistema debe permitir crear una cuenta mediante nombre, numero de telefono y credenciales requeridas.

- RF-002 \- Verificacion de telefono  
  El sistema debe permitir verificar el numero de telefono mediante un codigo de verificaciones.  
    
- RF-003 \- Inicio y cierre de sesion  
  El usuario debe poder iniciar y cerrar sesion de forma segura  
    
- RF-004 \- Gestion del perfil  
  El usuario debe poder consultar y modificar la informacion de su perfil

	

- RF-005 \- Estado de cuenta  
  El sistema debe permitir que una cuenta se encuentre activa, suspendida y/o bloqueada


**Ofertas de trabajo**

- RF-006 \- Crear oferta  
  Un usuario autorizado debe poder crear una oferta de trabajo  
    
- RF-007 \- Editar oferta  
  Un usuario debe modificar una oferta mientras se encuentre en un estado que lo permita  
    
- RF-008 \- Eliminar/cerrar oferta  
  El autor debe poder marcar una oferta como cerrada cuando ya no necesite trabajadores  
    
- RF-009 \- Categorizar oferta  
  Toda oferta debe pertenecer a una categoria  
    
- RF-010 \- Ubicación  
  La oferta debe permitir especificar una ubicacion a nivel apropiado para el municipio, sin exigir inicialmente una direccion exacta.  
    
- RF-011 \- Estado de oferta  
  El sistema debe gestionar estados como:  
  Publicada,  rechazada, cerrada, retirada, activa, inactiva


**Personas que buscan trabajo**

- RF-012 \- Crear un perfil laboral  
  El usuario debe poder indicar que esta buscando trabajo  
    
- RF-013 \- Informacion laboral  
  El usuario debe poder registrar habilidades, experiencia, disponibilidad y descripcion personal  
    
- RF-014 \- Activar/desactivar busqueda  
  El usuario debe poder indicar si actualmente esta disponible para trabajar


**Busqueda**

- RF-015 \- Consultar ofertas  
  Los usuarios deben poder consultar las ofertas publicada  
    
- RF-016 \- Filtrar ofertas  
  El sistema debe permitir filtrar por categorias y otros criterios definidos por el producto  
    
- RF-017 \- Buscar ofertas  
  El usuario debe poder buscar mediante texto  
    
- RF-018 \- Consultar perfiles laborales  
  Los usuarios autorizados deben poder encontrar personas que hayan indicado que buscan trabajo.


**Contacto**

- RF-019 \- Contactar usuario  
  El sistema debe proporcionar un mecanismo para iniciar contacto entre las parties, inicialmente mediante whatsapp  
    
- RF-020 \- Proteccion del contacto  
  El sistema debe controlar como y cuando se expone la informacion de contacto del usuario. 


**Moderación**

- RF-021 \- Moderacion de las publicaciones  
  Los administradores deben poder revisar publicaciones pendientes  
    
- RF-022 \- Aprobar publicacion  
  Un administrador debe poder aprobar una publicacion  
    
- RF-023 \- Rechazar publicacion  
  Un administrador debe poder rechazar una publicacion indicando un motivo  
    
- RF-024 \- Reportar publicacion  
  Los usuarios deben poder reportar una publicacion  
    
- RF-025 \- Reportar usuario  
  Los usuarios deben poder reportar a otro usuario  
    
- RF-026 \- Gestionar reportes  
  Los administradores deben poder gestionar y consultar los reportes  
    
- RF-027 \- Suspender usuario  
  Los administradores deben poder suspender una cuenta  
    
- RF-028 \- Historial de moderacion  
  El sistema debe poder registrar las acciones de moderacion realizadas


	Ej: Admin X \- rechazo oferta X \- XX/XX/XXXX 00:00 \- Motivo: Oferta falsa

**Administración**

- RF-029 \- Gestion de categorias  
  Los administradores deben poder, crear, editar y desactivar categorias  
    
- RF-030 \- Gestion de usuarios  
  Los administradores deben poder consultar el estado de las cuentas y aplicar acciones administrativas  
    
- RF-031 \- Panel administrativo  
  El sistema debe proporcionar un panel administrativo para gestionar publicaciones, usuarios y reportes