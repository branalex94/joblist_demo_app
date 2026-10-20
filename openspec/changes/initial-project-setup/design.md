# Design

## Context

See `proposal.md` for motivation and scope. El repositorio de la app contiene el documento de MVP pero aún no contiene aplicaciones frontend/backend. Las referencias son una API Spring Boot con PostgreSQL/JPA y seguridad JWT, y una aplicación Angular con Tailwind, tokens de diseño y componentes compartidos. La configuración OpenSpec actual no se parsea, por lo que el CLI ignora su contexto; las rutas de referencia se confirmaron inspeccionando directamente ambos proyectos.

## Goals / Non-Goals

**Goals:**

- Dejar frontend y backend ejecutables como esqueletos independientes dentro del repositorio.
- Reutilizar patrones de autenticación backend y sistema visual frontend que sean compatibles con los requisitos de la bolsa de trabajo.
- Definir límites de módulos y contratos que separen cuentas, ofertas, perfiles, postulaciones y moderación.
- Garantizar que la política de acceso al teléfono del postulante se aplique en el backend.

**Non-Goals:**

- Copiar el dominio de restaurante (productos, clientes y órdenes) a la app laboral.
- Implementar chat interno, pagos, MFA o un panel administrativo completo.
- Garantizar la veracidad de ofertas o identidad mediante automatización; las decisiones de verificación y moderación requieren revisión administrativa.

## Decisions

### Repositorios de referencia y límites de reutilización

Usar el proyecto Java como referencia de estructura REST, DTOs validados, separación controlador/servicio/repositorio, PostgreSQL/JPA, control de acceso Spring Security y tokens JWT/refresh. Reutilizar en Angular la guía de estilos, componentes UI, manejo de errores, guards e interceptor donde encajen. Portar y adaptar código explícitamente; no introducir una dependencia de ejecución entre repositorios ni copiar modelos y flujos de restaurante.

La referencia backend usa access JWT firmado con RSA (una hora), refresh token opaco de siete días almacenado como hash y rotación al renovar. La referencia frontend mantiene el access token en memoria y el refresh token en `sessionStorage`. Mantener la rotación/revocación del refresh token y reevaluar almacenamiento del navegador antes de adoptar ese detalle: el servidor debe seguir siendo la autoridad para permisos y estado de cuenta.

### Esqueleto de proyectos

Crear dos aplicaciones separadas en `backend/` y `frontend/`: Spring Boot con Java 17, Spring Security, validación, JPA y PostgreSQL; Angular con Tailwind y el sistema de diseño de referencia. Cada aplicación tendrá configuración por entorno, instrucciones locales y una verificación de compilación. Los secretos, claves RSA y credenciales de base de datos se inyectarán desde el entorno o un gestor de secretos y no se versionarán.

### Backend por capacidades

Organizar la API en módulos/controladores de autenticación y cuentas, ofertas y categorías, perfiles laborales, postulaciones/contacto, y administración/moderación. Los controladores validan y traducen solicitudes; los servicios aplican reglas de negocio; repositorios acceden a datos; DTOs delimitan campos de entrada/salida. Denegar por defecto y proteger rutas administrativas con permisos explícitos.

Usar PostgreSQL para usuarios, perfiles, empresas/verificación, ofertas, categorías, postulaciones, reportes y acciones de moderación. La postulación tendrá identificador, oferta, postulante, fecha y estado, con unicidad para impedir postulaciones activas duplicadas a la misma oferta. Mantener historial de acciones moderadoras.

### Política para revelar el contacto

La respuesta de listados públicos y perfiles no contiene teléfono. La consulta de postulaciones verifica en servidor que el actor es la empresa propietaria de la oferta y que su verificación está vigente. El teléfono del postulante se entrega únicamente cuando además existe su postulación a esa oferta. El indicador `contactAvailable` es calculado por el backend; nunca es una autorización recibida del cliente ni un claim confiable del JWT. Registrar acceso al contacto para auditoría sin copiar el teléfono a logs.

### Estados y moderación

Mantener separado el estado de publicación de la decisión de moderación, aunque ambos se expongan en una respuesta de API. Centralizar transiciones permitidas en servicios de dominio. Reportes únicos se cuentan por usuario y objetivo; diez reportantes distintos envían una publicación a revisión. La regla documentada de reincidencia (cinco nuevos reportes después de una suspensión temporal) genera suspensión permanente y conserva apelación e historial.

### Contratos HTTP iniciales

- `POST /api/auth/register`, `/verify-phone`, `/login`, `/refresh`, `/logout` para cuentas y sesión.
- `GET/PATCH /api/me` para el perfil de cuenta.
- `GET/POST /api/offers`, `GET/PATCH /api/offers/{id}` y `POST /api/offers/{id}/close` para ofertas.
- `GET/PUT /api/me/job-seeker-profile` y `GET /api/job-seeker-profiles` para perfiles laborales, con búsqueda autenticada.
- `POST /api/offers/{id}/applications`, `GET /api/me/applications` y `GET /api/company/offers/{id}/applications` para postulaciones.
- `GET /api/company/applications/{id}/contact` para consulta protegida del teléfono.
- `/api/reports` y `/api/admin/**` para reportes y acciones administrativas, con autorización por rol.

Paginación, filtros, validación y respuestas de error deben ser consistentes; respuestas públicas y administrativas usarán DTOs distintos para reducir exposición accidental de datos.

### Frontend

Separar `core` (sesión, cliente HTTP, guards, manejo de errores y layout), `shared` (componentes de diseño) y `features` (auth, ofertas, perfil laboral, postulaciones y administración). La interfaz puede mostrar/ocultar la acción de contacto según el indicador retornado, pero todo acceso real sigue protegido por el backend. Las pantallas administrativas se limitan al flujo de revisión de reportes/ofertas y gestión básica descritos para el MVP.

## Risks / Trade-offs

- [La configuración OpenSpec no se parsea y omite las rutas de referencia] → Normalizar `openspec/config.yaml` en el trabajo de setup y validar que OpenSpec lea el contexto antes de producir más artefactos.
- [La copia literal del ejemplo podría conservar decisiones de seguridad inadecuadas para este producto] → Reutilizar patrones y verificar ciclo de vida de tokens, CORS, CSRF, rate limits y almacenamiento con los requisitos reales.
- [La lógica de contacto puede filtrarse por DTOs o endpoints alternos] → Centralizar la autorización y probar casos de propietario verificado, propietario no verificado y usuario ajeno en todos los endpoints de postulaciones.
- [Los umbrales automáticos pueden castigar reportes maliciosos] → Conservar reportantes únicos, auditoría, motivo de sanción y apelación.
- [No se conoce aún el proveedor de SMS ni el alojamiento de producción] → Mantener integración de envío de códigos detrás de una interfaz y configuración externa; esto no bloquea el esqueleto local.

## Migration Plan

No hay datos existentes que migrar. Crear primero los esqueletos y configuraciones locales, luego esquema de persistencia y módulos base, después contratos de API y pantallas por capacidad. No desplegar la regla de contacto hasta que exista control de autorización server-side y se validen los escenarios de acceso permitidos y denegados.

## Open Questions

- Proveedor de SMS para verificación de teléfono y canal de recuperación de cuenta.
- Entorno de alojamiento y estrategia de despliegue para frontend, API y PostgreSQL.
- Campos y procedimiento documental exactos para verificar una empresa, más allá del estado aprobado/rechazado por administración.
- Si las postulaciones pueden retirarse y qué transiciones tendrán después de ser enviadas.
