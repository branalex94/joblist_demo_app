# Proposal

## Why

La carpeta de la aplicación aún no contiene el esqueleto de frontend y backend ni contratos funcionales que permitan implementar el MVP de forma consistente. Este cambio establece ambos proyectos y declara como alcance de producto los requisitos del documento `docs/MVP Portal de trabajo Pto Asis.md`, incluyendo las decisiones confirmadas sobre postulaciones y exposición del contacto.

## What Changes

- Preparar el esqueleto del frontend Angular y del backend Spring Boot siguiendo los proyectos de referencia configurados para autenticación, seguridad, estructura REST y componentes/estilos.
- Definir contratos funcionales para cuentas y autenticación, ofertas, perfiles laborales, búsqueda, postulaciones, contacto protegido y moderación/administración.
- Persistir cada postulación en la plataforma. Una empresa verificada puede consultar el teléfono del postulante solo para una postulación asociada a una oferta de su propiedad; la autorización se verifica en el backend.
- Mantener fuera del MVP el chat interno, los pagos, la autenticación multifactor y un panel administrativo completo.

## Capabilities

### New Capabilities

- `user-auth`: registro, verificación de teléfono, autenticación, sesión, perfil de cuenta y estado de cuenta.
- `job-offers`: creación, edición, ciclo de vida, categorías, consulta, filtros y búsqueda de ofertas de trabajo y servicios.
- `job-seeker-profiles`: perfil laboral, disponibilidad y consulta autorizada de personas que buscan empleo.
- `job-applications`: postulaciones persistidas y acceso condicionado al contacto del postulante por empresas verificadas.
- `moderation`: reportes, revisión y decisiones de moderación, suspensión y trazabilidad administrativa.

### Modified Capabilities

Ninguna. El proyecto no tiene especificaciones existentes.

## Impact

- Nuevos proyectos frontend y backend dentro del repositorio, con configuración de desarrollo y estructura inicial para las capacidades declaradas.
- El backend deberá exponer una API REST autenticada con JWT, roles/permisos y autorización sobre recursos; la verificación de empresa y la propiedad de la oferta se comprobarán en servidor.
- Persistencia relacional para usuarios, perfiles, ofertas, postulaciones, categorías, reportes y acciones de moderación.
- El documento de referencia de producto es `docs/MVP Portal de trabajo Pto Asis.md`; las bases técnicas y visuales se encuentran en los proyectos de referencia indicados en `openspec/config.yaml`.
