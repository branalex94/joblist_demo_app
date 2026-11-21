# Proposal

## Why

La sección 10 pide un "dashboard público" y un "dashboard de usuario registrado". Hoy la ruta raíz `''` muestra `DesignGuideComponent` (la guía de estilos), no hay página de inicio para usuarios registrados y cada pantalla repite su propia cabecera con enlaces distintos: no existe una navegación global. Es lo último que falta para que el piloto (hito A) sea presentable: todo el flujo principal ya está implementado y archivado (#4 a #8 y #12).

> Depende de `add-logout-ui` (archivado; su botón pasa al layout) y se implementa después de #4 a #8 y #12 (archivados).

## Decisiones confirmadas

- **Una sola ruta `/` con dos vistas:** sin sesión muestra el dashboard público; con sesión, el dashboard de usuario. Así `/` sirve como destino por defecto para todos.
- **Dashboard público:** buscador, categorías, ofertas recientes y llamados a registrarse o publicar. Sin métricas públicas: `add-admin-metrics` no está implementado y no existe endpoint público de métricas; quedan para ese change.
- **Dashboard de usuario:** mis ofertas con su estado, mis postulaciones, estado del perfil laboral, avisos de moderación y accesos rápidos (publicar oferta, verificar empresa, buscar trabajadores).
- **Los avisos de moderación se muestran sin marcar de leídos:** el backend (`GET /notifications/mine`) no ofrece una acción para marcarlos como leídos, así que la interfaz no distingue nuevos de leídos.
- **Layout global:** una cabecera con navegación compartida por las pantallas de la persona usuaria (ofertas, postulaciones, perfil, cuenta, verificación de empresa). Reemplaza las cabeceras propias de esas pantallas. Las pantallas de autenticación y las administrativas conservan su propia cabecera.
- **Destino por defecto `/`:** la constante `DEFAULT_DESTINATION` pasa de `/offers` a `/` (lo anticipó `add-password-recovery-ui`); lo usan el inicio de sesión, el cierre de sesión, las guardas y la ruta `**`.
- **Guía de diseño solo en desarrollo:** `/design-guide` se registra únicamente en builds que no son de producción.
- **El buscador del dashboard público abre `/offers` con los filtros:** la lista de ofertas pasa a leer `q` y `categoryId` de la dirección.
- **Alcance completo en un solo change:** layout, dashboard público y dashboard de usuario, con los avisos de moderación incluidos (el backend ya existe).

## What Changes

- Nueva ruta raíz `/` con el dashboard público (sin sesión) o el de usuario (con sesión); la guía de diseño pasa a `/design-guide`, solo en desarrollo.
- Nuevo layout con navegación global que envuelve las pantallas de la persona usuaria, con el enlace «Moderación» según el rol y «Cerrar sesión»; se retiran las cabeceras propias de esas pantallas.
- `DEFAULT_DESTINATION` pasa a `/`.
- La lista de ofertas (`/offers`) aplica `q` y `categoryId` recibidos en la dirección.
- Cada sección del dashboard de usuario carga por separado, con su estado de carga y su error, sin bloquear las demás.

## Capabilities

### New Capabilities

- `home-dashboards`: dashboard público, dashboard de usuario, layout con navegación global y ruta de la guía de diseño.

### Modified Capabilities

- `user-auth`: el destino por defecto de la interfaz pasa a `/`, el cierre de sesión lleva allí y el enlace «Moderación» vive en el layout.
- `job-offers`: la lista de ofertas lee `q` y `categoryId` de la dirección.

## Estándares aplicables

- **Convenciones de frontend** (`docs/frontend_conventions.md`): componentes con `.ts`, `.html` y `.css` externos en su carpeta, reutilización de `core/*` y `shared/ui`, estado de carga con texto contextual, acciones deshabilitadas durante la solicitud y errores sin bloquear la pantalla.
- **Contrato de la API** (spec `api-contract` y `openspec/config.yaml`): no se agregan ni modifican endpoints; el frontend solo lee el sobre en `ApiHttpService`.
- **Formato HTML/CSS/SCSS** (Prettier, `openspec/config.yaml`).
- Este change no define ni modifica ningún estándar.

## Endpoints

- **Ninguno nuevo ni modificado.** El frontend consume los existentes: `GET /offers`, `GET /categories`, `GET /offers/mine`, `GET /applications/mine`, `GET /profiles/me`, `GET /notifications/mine` y `GET /me`. Todos cumplen el contrato de la API sin cambio.

## Impact

- Frontend: `app.routes.ts`, `core/navigation/default-destination.ts`, nuevo layout en `core/layout`, nuevas páginas en `features/home`, servicios `core/*` (avisos de moderación, perfil propio, listados recientes) y las pantallas que hoy llevan cabecera propia.
- Backend: ninguno. `scripts/e2e-api.ps1` y `docs/api.md` no cambian.
- `docs/TODO.md` y `docs/orden-de-implementacion.md`.

## Configuración para producción

No requiere.

## Fuera de alcance

- Métricas públicas o de administración (`add-admin-metrics`).
- Marcar avisos de moderación como leídos (no hay endpoint).
- Cabecera común para las pantallas administrativas y de autenticación.
- Traducir los rótulos de dominio (`localize-domain-labels`, #30) y las transiciones entre pantallas (`add-ui-transitions`, #31).

## Pendientes

Ninguno que bloquee la implementación.
