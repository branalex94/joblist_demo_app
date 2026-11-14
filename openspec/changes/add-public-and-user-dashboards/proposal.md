# Proposal

## Why

La sección 10 pide un "dashboard público" y un "dashboard de usuario registrado". Hoy la ruta raíz `''` muestra `DesignGuideComponent` (la guía de estilos) y no hay página de inicio para usuarios registrados ni navegación global.

## What Changes

- Reemplazar la ruta raíz por un dashboard público: buscador, categorías, ofertas recientes y llamados a registrarse o publicar.
- Agregar un dashboard para usuarios autenticados con:
  - mis ofertas y su estado
  - mis postulaciones
  - estado del perfil laboral
  - avisos de moderación
  - accesos rápidos (publicar, verificar empresa)
- Agregar un layout con navegación global: accesos de administrador según el rol y el botón de cerrar sesión de `add-logout-ui`.
- Mover la guía de diseño a una ruta solo de desarrollo (`/design-guide`) o excluirla del build de producción.

## Capabilities

### New Capabilities

- `home-dashboards`: páginas de inicio pública y de usuario registrado.

### Modified Capabilities

Ninguna.

## Impact

- Frontend: `app.routes.ts`, nuevo layout en `core`, nuevas páginas en `features/home`.
- Backend: probablemente ninguno; reutiliza `/offers`, `/offers/mine`, `/applications/mine` y `/notifications/mine`.

## Configuración para producción

No requiere.

## Dudas abiertas

1. ¿Qué debe mostrar el dashboard público además del buscador y las ofertas recientes (ej. métricas públicas de `add-admin-metrics`)?
2. ¿Se conserva la guía de diseño en producción?
