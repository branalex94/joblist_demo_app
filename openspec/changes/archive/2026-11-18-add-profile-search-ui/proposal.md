# Proposal

## Why

RF-018 pide que los usuarios autorizados encuentren personas que buscan trabajo. El backend expone `GET /api/profiles?q=` (perfiles disponibles y visibles), pero no hay pantalla para buscarlos. Además, la respuesta pública incluye el nombre completo de la persona, que permite ubicarla fuera de la plataforma sin que ella haya iniciado ningún contacto.

## Decisiones confirmadas

- **Quién busca:** cualquier usuario autenticado, sin restricción por rol (es lo que el backend ya hace).
- **Contacto:** la búsqueda no ofrece ningún contacto. Una empresa no puede escribirle a un trabajador que encontró. El contacto solo se expone cuando el trabajador se postula a una oferta, como ya define `job-applications`. La iniciativa es siempre del trabajador.
- **Privacidad de identidad:** la API pública de perfiles devuelve el nombre recortado (nombre de pila e inicial del primer apellido, por ejemplo «Carlos M.»), no el nombre completo. El recorte se hace en el backend.
- **Filtros:** solo texto (`q`); sin filtros por categoría ni disponibilidad.

## What Changes

- Agregar la página «Buscar trabajadores» con búsqueda por texto, paginación y orden por actualización.
- Mostrar tarjetas con nombre recortado, habilidades, experiencia, descripción y fecha de actualización, sin teléfono, documento, dirección ni botón de contacto. La página explica que el contacto solo se comparte cuando la persona se postula a una oferta.
- Backend: `GET /api/profiles` devuelve el nombre recortado en `fullName`. Sin otros cambios de contrato.
- Crear `core/profiles/profiles-api.service.ts` con la búsqueda; el perfil propio (`/profiles/me`) no se toca.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-seeker-profiles`: se agregan requisitos de privacidad de identidad, de ausencia de contacto desde la búsqueda y escenarios de la pantalla.

## Estándares

Aplican: contrato de la API (`api-contract`), `docs/frontend_conventions.md` (carpeta propia por pantalla, estados de carga y error, `aria-busy`/`role="status"`), el patrón de listados paginados con `getAllPages`/`Page<T>` y la regla de privacidad de `job-seeker-profiles` y `job-applications`. Este change no define ni modifica estándares.

## Impact

- Endpoint modificado: `GET /api/profiles` (solo el valor de `fullName`). Cumple el contrato: éxito 200 con `ApiResponse<PageResponse<...>>`; errores 401 `UNAUTHENTICATED` y 400 `INVALID_PARAMETER` (sort o paginación inválidos), sin cambios.
- Backend: `JobSeekerProfileService.search`, con prueba unitaria y de contrato.
- Frontend: nuevo `core/profiles/profiles-api.service.ts` (+ spec), nueva página en `features/profiles/pages/profile-search`, ruta `/workers` con `authGuard`, y enlace de acceso.
- `docs/api.md`: documentar el nombre recortado en `GET /profiles`. `scripts/e2e-api.ps1`: ajustar si valida `fullName` de la búsqueda.
- Relación con otros changes: no depende de `add-whatsapp-contact` (el contacto sigue solo en postulaciones) ni de `clarify-publisher-eligibility`.

## Configuración para producción

No requiere.
