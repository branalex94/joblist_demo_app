# Design

## Context

- `app.routes.ts` sirve `''` con `DesignGuideComponent`, importado de forma estática (entra en el paquete principal, también en producción). El resto de las rutas son `loadComponent` planas; `authRoutes` y `adminRoutes` se agregan como arreglos.
- No existe layout: `AppComponent` solo tiene `<router-outlet />`. Cada pantalla repite su propia `<header>` (marca, enlaces, `app-admin-link`, `app-logout-button`) y su CSS (`header`, `.brand`, `header nav`, regla `:host` con `min-height: 100vh`). Las cabeceras no son uniformes: unas son una navegación completa (`/offers`), otras un enlace «← Volver…» más «Mi cuenta» (`/my-applications`, `/offers/{id}`). Las pantallas administrativas tienen otra cabecera («Bolsa de trabajo · Moderación»).
- `DEFAULT_DESTINATION` (`core/navigation/default-destination.ts`) vale `/offers` y su comentario anticipa este cambio; lo usan `login-page`, `guestGuard`, `adminGuard`, `LogoutButtonComponent` y la ruta `**`.
- `SessionService.isAuthenticated` es un `signal` (el `accessToken`); `APP_INITIALIZER` restaura la sesión antes de montar, así que al abrir `/` ya se sabe si hay sesión. `AdminLinkComponent` ya consulta `GET /me` solo con sesión y oculta el enlace si falla.
- Datos disponibles sin tocar el backend: `GET /offers` (público, orden por defecto `createdAt` descendente con `id` de desempate, paginado), `GET /categories`, `GET /offers/mine` (orden `createdAt` desc), `GET /applications/mine` (orden `appliedAt` desc), `GET /profiles/me` (`data` nulo si no hay perfil; `available` y `publiclyVisible` en el perfil) y `GET /notifications/mine` (orden `createdAt` desc; `ModerationNoticeResponse` con `action`, `reason`, `createdAt` y `readAt`). No hay frontend para los avisos todavía, y no existe acción para marcarlos como leídos.
- `OffersApiService.search` fija `size` en 12 y la lista de ofertas no lee la dirección (no usa `ActivatedRoute`).
- Ver proposal.md para las decisiones de producto.

## Goals / Non-Goals

**Goals:**
- Una página de inicio que presente la plataforma sin sesión y resuma la actividad de la persona con sesión.
- Una navegación global única, sin cabeceras duplicadas ni divergentes.
- Dejar la guía de diseño fuera del paquete de producción.

**Non-Goals:**
- Endpoints, métricas o cambios en el backend.
- Cabecera común para las pantallas administrativas y de autenticación.
- Rotular los estados y acciones de dominio en español (`localize-domain-labels`, #30) más allá de los rótulos que ya existen; las secciones nuevas reutilizan los rótulos de las pantallas actuales cuando existen y caen al valor sin traducir en los demás.

## Decisions

1. **Una ruta `/` con un `HomePageComponent` que elige la vista.** Un componente de ruta (`features/home/pages/home`) lee `SessionService.isAuthenticated()` y renderiza `<app-public-dashboard>` o `<app-user-dashboard>`. Como la lectura es un signal, el cierre de sesión estando en `/` cambia la vista sin recargar. Alternativas: dos rutas (`/` y `/dashboard`) con redirección según la sesión, descartada porque exige que `DEFAULT_DESTINATION` dependa de la sesión y duplica la lógica de destino; y un guard que elija el componente, descartada por ser más indirecta sin ganar nada. Los dos dashboards son componentes de `features/home/components`, cada uno con `.ts`, `.html` y `.css`.
2. **Layout como ruta padre sin cambiar las URL.** `AppShellComponent` (`core/layout/app-shell`) lleva la cabecera y un `<router-outlet />`. `app.routes.ts` agrupa bajo una ruta padre `path: ''` con `children` las rutas de la persona usuaria (`''`, `offers…`, `publish-offer`, `my-applications`, `workers`, `job-profile`, `account`, `company-verification`); `authRoutes`, `adminRoutes`, `design-guide` y `**` quedan fuera. Los segmentos de los hijos no cambian, así que ninguna URL ni guarda cambia. Alternativa: envolver cada pantalla con un componente `<app-shell>` (más repetición y riesgo de cabeceras duplicadas); descartada.
3. **El layout es dueño del fondo y la altura; las pantallas conservan su `<main class="shell">`.** El layout aplica el fondo y `min-height: 100vh`, y limita la cabecera al mismo ancho (1120 px con relleno de 26 px, 16 px en pantallas de 600 px o menos) que `.shell`. Cada pantalla pierde su `<header>`, las reglas `header`, `.brand` y `header nav` de su CSS, y la altura mínima de `:host`. No se toca nada más de su CSS. Así hay un solo `<main>` por pantalla y la cabecera común queda fuera de él.
4. **Cabecera.** `AppHeaderComponent` (`core/layout/app-header`) renderiza la marca («Bolsa de trabajo · Puerto Asís», enlace a `/`), «Oportunidades» y, según `SessionService.isAuthenticated()`:
   - sin sesión: «Iniciar sesión» y «Crear cuenta»;
   - con sesión: «Publicar oferta», «Mis postulaciones», «Mi perfil laboral», «Buscar trabajadores», «Mi cuenta», `<app-admin-link />` y `<app-logout-button />`.
   Reutiliza `AdminLinkComponent` y `LogoutButtonComponent` tal como están (el primero ya hace `GET /me` solo con sesión). Mantiene la lista de enlaces en un arreglo de datos en el componente, para recorrerla con `@for`. Debajo de 600 px la navegación se envuelve en varias líneas (como las cabeceras actuales), sin menú desplegable: es lo que hoy hace cada pantalla y evita un patrón nuevo. Alternativa descartada: menú hamburguesa; es un cambio de interacción que no pide el proposal.
5. **Servicios de datos en `core/*`, sin duplicar.**
   - `OffersApiService.search` acepta un `size` opcional (12 por defecto) y el dashboard público lo reutiliza para las ofertas recientes; se agrega `OffersApiService.mineRecent(size)` (`GET /offers/mine?size=`, `Page<OwnOffer>`) porque `mine()` recorre todas las páginas.
   - `ApplicationsApiService.mineRecent(size)` análogo (`GET /applications/mine?size=`).
   - `ProfilesApiService.own()` (`GET /profiles/me`, `OwnProfile | null`); `job-seeker-profile-page` hoy lo hace con `ApiHttpService` directo y no se refactoriza (fuera de alcance).
   - Servicio nuevo `core/moderation/notices-api.service.ts` con `mine(size)` (`GET /notifications/mine`) y el modelo `ModerationNotice`.
   Cada método devuelve `Page<T>`; la interfaz usa `content` y `page.totalElements`. El sobre se lee solo en `ApiHttpService`.
6. **Secciones independientes.** Cada sección del dashboard de usuario (`mis ofertas`, `mis postulaciones`, `perfil`, `avisos`) es un componente propio con sus signals `loading`, `error` y datos, y dispara su carga al iniciar; el dashboard no espera a ninguna. Se reutilizan `app-card`, `app-loading-state`, `app-error-state` y `app-badge`. Una falla se muestra con `app-error-state` en esa sección y no afecta a las demás. Los componentes de sección son compartidos entre ambos dashboards solo si tienen un uso común; aquí cada dashboard tiene los suyos.
7. **Buscador y categorías del dashboard público navegan a `/offers` con parámetros.** El buscador hace `router.navigate(['/offers'], { queryParams: { q } })` y cada categoría `{ categoryId }`. `OffersPageComponent` lee `ActivatedRoute.snapshot.queryParamMap` en `ngOnInit`: `q` (texto) y `categoryId` (entero positivo); un valor inválido se ignora y un `categoryId` ausente de las categorías cargadas se descarta antes de la primera búsqueda (la primera búsqueda espera a las categorías para no consultar con un filtro inexistente). No se sincroniza la dirección cuando la persona cambia los filtros en la pantalla: queda como hoy. Alternativa descartada: reescribir la dirección en cada búsqueda; es más de lo pedido.
8. **Destino por defecto.** `DEFAULT_DESTINATION = '/'`, con el comentario actualizado. La ruta `**` usa `redirectTo: DEFAULT_DESTINATION.slice(1)` que pasa a ser `''`: válido en Angular. Se verifican en las pruebas el login, `guestGuard`, `adminGuard`, el cierre de sesión y `**`.
9. **Guía de diseño solo en desarrollo.** La ruta vive en `design-guide/design-guide.routes.ts` (con `loadComponent` de la guía) y el build de producción la reemplaza por `design-guide.routes.production.ts` (solo `redirectTo: ''`) con un `fileReplacements` de `angular.json`, igual que ya se hace con `environment`. Una condición `environment.production` en `app.routes.ts` no sirve: el compilador no la elimina y el fragmento de la guía seguía en el paquete de producción. Alternativa: dejar la ruta y ocultar los enlaces; descartada, porque seguiría en el paquete.
10. **Avisos de moderación.** Se muestran en orden más reciente primero, con el motivo (`reason`) y la fecha; el rótulo de la acción reutiliza el mapa de acciones que exista y, si no, el valor tal cual (#30 lo traducirá). Sin distinción nuevo/leído (no hay endpoint). Los textos de motivo se muestran como texto, nunca como HTML.
11. **Formato.** Todo HTML y CSS nuevo o tocado se formatea con Prettier (`npm run format` en `frontend`).

## Cumplimiento

- **Contrato de la API:** no se agrega ni modifica ningún endpoint; los modelos y servicios de `core/*` consumen formas existentes y el sobre solo se lee en `ApiHttpService`. Todo listado se pide paginado con `size` pequeño; no se recorren páginas para el dashboard. Sin endpoints no hay `ErrorCode` nuevos ni cambios en `docs/api.md` ni en `scripts/e2e-api.ps1`.
- **`docs/frontend_conventions.md`:** componentes con archivos `.ts`, `.html` y `.css` externos en su carpeta (`core/layout`, `features/home`), reutilización de `core/*` y `shared/ui`, estado de carga con `role="status"` y `aria-busy`, acciones deshabilitadas durante la solicitud y errores sin bloquear la pantalla (cada sección falla por separado).
- **Pruebas:** cada componente y servicio nuevo, y cada modificado, con su `.spec.ts` (los servicios con `HttpTestingController`, los componentes con sus casos de carga, vacío y error).
- **Specs:** `home-dashboards` (nueva), `user-auth` (destino por defecto, cierre de sesión y enlace de moderación) y `job-offers` (filtros desde la dirección).
- No se define ni modifica ningún estándar transversal.

## Risks / Trade-offs

- [Retirar la cabecera de nueve pantallas es un cambio ancho y mecánico] → Cada pantalla se verifica con su spec (una sola cabecera, sin enlaces perdidos) y con el recorrido en el navegador; el cambio de cada pantalla se limita a quitar su `<header>`, sus reglas de cabecera y la altura de `:host`.
- [Se pierden los enlaces «← Volver…» de `/offers/{id}` y `/my-applications`] → La cabecera global siempre ofrece «Oportunidades» y «Mis postulaciones»; el detalle de oferta puede conservar un enlace de retorno propio dentro de su contenido si hace falta.
- [`AdminLinkComponent` consulta `GET /me` en cada pantalla con layout] → El layout se monta una sola vez para todas sus rutas hijas, así que la consulta ocurre una vez por entrada a la interfaz y no por pantalla.
- [`/` mezcla dos vistas en una ruta] → La vista depende de un signal observable y se prueba con ambos estados y con el cambio en caliente (cierre de sesión).
- [Los avisos no tienen estado de lectura] → Se aclara en la propia sección que son los últimos avisos; marcarlos como leídos queda para un change con endpoint.
- [Un `categoryId` de la dirección apunta a una categoría borrada] → Se ignora tras cargar las categorías y la lista se consulta sin filtro.
