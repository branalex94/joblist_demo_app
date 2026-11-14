# Proposal

## Why

RF-018 pide que los usuarios autorizados encuentren personas que buscan trabajo. El backend expone `GET /api/profiles?q=` (perfiles disponibles y públicos), pero no hay pantalla para buscarlos.

## What Changes

- Agregar la página "Buscar trabajadores" con búsqueda por texto y paginación.
- Mostrar tarjetas con habilidades, experiencia, disponibilidad y descripción, sin teléfono ni datos sensibles (8I).
- Definir cómo se contacta a un trabajador encontrado (ver dudas).

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-seeker-profiles`: escenarios de interfaz y, según la decisión, regla de contacto.

## Impact

- Frontend: `profiles-api.service.ts`, nueva página en `features/profiles`, ruta y enlace en la navegación.
- Backend: depende de las dudas (restricción por rol o endpoint de contacto).

## Configuración para producción

No requiere.

## Dudas abiertas

1. ¿Quiénes son los "usuarios autorizados"? Hoy basta con estar autenticado. ¿Debería limitarse a empresas verificadas (`EMPLOYER`)?
2. ¿Una empresa puede contactar a un trabajador encontrado (WhatsApp) sin que este se haya postulado? Sería coherente con "el trabajador indicó que busca trabajo", pero expone su número más allá de la regla actual de postulaciones.
3. ¿Filtros adicionales (categoría, disponibilidad)? Hoy solo hay texto.
