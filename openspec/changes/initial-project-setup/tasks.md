# Tasks

## 1. Preparar el workspace y configuración

- [x] 1.1 Corregir `openspec/config.yaml` para que OpenSpec cargue las dos rutas de referencia y comprobarlo con `openspec context --json`.
- [x] 1.2 Definir estructura `backend/` y `frontend/`, documentación de arranque, configuración por entorno y exclusión de secretos; verificar que ambos proyectos arrancan localmente según sus README.

## 2. Crear el esqueleto backend

- [x] 2.1 Crear la aplicación Spring Boot con Java 17, PostgreSQL/JPA, validación y Spring Security; verificar compilación y arranque con configuración local.
- [x] 2.2 Configurar JWT firmado, expiración de access token, refresh token opaco con hash, rotación y revocación; cubrir login, refresh y logout con pruebas de servicio/API.
- [x] 2.3 Configurar autorización por defecto, roles administrativos, CORS explícito y manejo uniforme de errores; verificar respuestas 401/403, rutas públicas y rechazo de origen no permitido.
- [x] 2.4 Establecer DTOs validados y separación de controladores, servicios y repositorios; verificar que no se serializan entidades ni datos sensibles directamente.

## 3. Crear el esqueleto frontend

- [x] 3.1 Crear la aplicación Angular con Tailwind y adaptar tokens, estilos globales y componentes UI reutilizables; verificar compilación y página de guía visual.
- [x] 3.2 Crear módulos core/shared/features, cliente HTTP, interceptor, guards, estados de carga/error y estructura de rutas; verificar navegación y manejo de errores.
- [x] 3.3 Implementar integración de sesión con la API y estrategia de almacenamiento de tokens revisada para este producto; verificar login, renovación y cierre de sesión.

## 4. Implementar cuentas y empresas

- [x] 4.1 Implementar registro, verificación de teléfono mediante proveedor configurable, login, renovación, logout, recuperación y gestión del perfil; verificar validaciones, límites y casos de credenciales inválidas.
- [x] 4.2 Implementar estado de cuenta, roles y solicitud/revisión de verificación de empresa; verificar que cuentas suspendidas no pueden iniciar/renovar sesión y empresas no verificadas no reciben permisos exclusivos.
- [x] 4.3 Crear formularios y vistas de registro, login, perfil y estado de verificación; verificar estados de validación, carga y error contra la API.

## 5. Implementar ofertas, categorías y perfiles laborales

- [x] 5.1 Crear persistencia y API para categorías y ofertas de empleo/servicios, con autoría, validación y estados; verificar creación, edición, cierre y transiciones no permitidas.
- [x] 5.2 Implementar aprobación previa cuando aplique, reglas de publicación, visibilidad pública, filtros y búsqueda paginada; verificar que ofertas pendientes, rechazadas, inactivas y cerradas no aparezcan como activas.
- [x] 5.3 Implementar perfiles laborales, habilidades, experiencia y disponibilidad, con consulta autenticada y campos públicos limitados; verificar activación/desactivación y privacidad.
- [x] 5.4 Crear pantallas de listado, búsqueda, detalle, publicación/edición y perfil laboral reutilizando el sistema visual; verificar integración con los contratos de API y adaptación responsive.

## 6. Implementar postulaciones y contacto protegido

- [x] 6.1 Crear persistencia y API de postulaciones, incluyendo unicidad por postulante/oferta y estados iniciales; verificar postulación válida, duplicada y contra oferta no disponible.
- [x] 6.2 Implementar consulta y gestión de postulaciones por titular y empresa propietaria; verificar aislamiento entre empresas y datos entregados según rol.
- [x] 6.3 Implementar consulta de contacto del postulante con autorización server-side por empresa verificada, propiedad de oferta y postulación existente; verificar casos permitidos y denegados y que teléfonos no aparecen en listados ni logs.
- [x] 6.4 Crear pantallas de postulación, historial del postulante y postulaciones recibidas por empresa, con indicador de contacto calculado por backend; verificar que el cliente no puede habilitar el contacto manipulando el indicador.

## 7. Implementar moderación y administración MVP

- [x] 7.1 Implementar reportes de ofertas/usuarios, deduplicación por reportante y cola de revisión; verificar que diez usuarios distintos activan revisión y reportes repetidos no inflan el conteo.
- [x] 7.2 Implementar acciones de moderación, motivos, notificaciones, suspensiones, apelaciones e historial auditable; verificar permisos, trazabilidad y acceso bloqueado para cuentas suspendidas.
- [ ] 7.3 Aplicar regla de reincidencia de cinco reportes posteriores a suspensión temporal y permitir apelación; verificar registro de causa y resultado.
- [ ] 7.4 Implementar gestión administrativa de usuarios y categorías, además de vistas básicas para ofertas/reportes/usuarios; verificar rutas protegidas y cambios reflejados en consultas públicas.

## 8. Integración del MVP

- [ ] 8.1 Integrar frontend, backend y PostgreSQL con configuración local reproducible; verificar arranque coordinado y persistencia tras reiniciar los servicios.
- [ ] 8.2 Recorrer flujos completos de registro, verificación, publicación, moderación, postulación y revelación de contacto; verificar los escenarios permitidos y denegados definidos por las specs.
- [ ] 8.3 Completar documentación de API, configuración, seguridad y ejecución local; verificar que una persona desarrolladora puede levantar ambos proyectos siguiendo únicamente la documentación.
