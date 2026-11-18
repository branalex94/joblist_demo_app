# Design

## Context

Ver `proposal.md` para el motivo y las decisiones. `GET /api/profiles` ya existe, es paginado, ordena por `updatedAt` y devuelve `PublicJobSeekerProfileResponse { fullName, skills, experience, bio, updatedAt }`. Hoy `fullName` es el nombre completo de la cuenta. El frontend tiene `ApiHttpService` (con `get`, `getAllPages` y `Page<T>` en `core/models/page.model.ts`), `OffersPageComponent` como referencia de página con búsqueda, y componentes en `shared/ui` (button, card, badge, request-state). No hay `core/profiles`.

## Goals / Non-Goals

**Goals**
- Pantalla de solo lectura para buscar trabajadores, sin vía de contacto.
- Que la API pública no revele el nombre completo.

**Non-Goals**
- Contacto, solicitudes, consentimiento o WhatsApp desde la búsqueda.
- Filtros por categoría o disponibilidad, restricción por rol, cambios de esquema de base de datos.

## Decisions

### 1. El nombre se recorta en el servicio, no en la UI
`JobSeekerProfileService.search` aplica una función pura `displayName(fullName)` (en la capa de aplicación de `profiles`) que devuelve el primer token y la inicial del segundo token seguida de punto, o solo el primer token si hay uno solo.

- Reglas: se normalizan espacios; un nombre en blanco devuelve cadena vacía; la inicial se pone en mayúscula.
- Limitación conocida: en «Juan Carlos Pérez» el segundo token es «Carlos», y la salida es «Juan C.». No se intenta distinguir nombres compuestos de apellidos, porque no se guarda esa separación y adivinar es frágil.
- Alternativa descartada: recortar en Angular. No protege nada, porque la API seguiría entregando el nombre completo.
- Alternativa descartada: campo nuevo `displayName` junto a `fullName`. Un recurso tiene un único DTO y conservar `fullName` completo contradice el objetivo; se mantiene el nombre del campo y cambia su contenido.
- El perfil propio (`/profiles/me`) conserva el nombre completo: es la propia persona.

### 2. Sin cambios de forma en el endpoint
Retorno `ApiResponse<PageResponse<PublicJobSeekerProfileResponse>>`, orden por defecto `updatedAt` descendente con `id` de desempate, lista blanca de sort `updatedAt`, paginación en base de datos con `PageRequests.resolve`. La consulta ya evita pasar nulos sin tipo (`searchText` normaliza a cadena vacía) y está cubierta por `ProfileSearchIntegrationTest`. `ErrorCode` usados: `UNAUTHENTICATED` (401) e `INVALID_PARAMETER` (400); no se crean nuevos.

### 3. Servicio y modelo del frontend
`core/profiles/profiles-api.service.ts` expone `search({ q, page, size, sort })` sobre `ApiHttpService.get<Page<PublicProfile>>`, con `PublicProfile { fullName, skills, experience, bio, updatedAt }`. Solo envía `q` si tiene texto tras `trim`. Se usa `get` (una página) y no `getAllPages`, porque la pantalla pagina.

### 4. Página
`features/profiles/pages/profile-search/` con `.ts`, `.html` y `.css` externos (como el resto del proyecto, que usa `.css`), componente standalone y ruta lazy `workers` con `authGuard` y título «Buscar trabajadores». Reutiliza `shared/ui` (card, button, badge, request-state) y el patrón de `OffersPageComponent`: campo de texto, selector de orden (`updatedAt,desc` / `updatedAt,asc`), tarjetas y paginación sobre `data.page`. Estados según `docs/frontend_conventions.md`: carga con `aria-busy` y `role="status"`, campo y acciones deshabilitados durante la solicitud, resultados previos conservados al recargar y error mostrado sin bloquear. Un aviso fijo explica que el contacto solo se comparte cuando la persona se postula a una oferta.

### 5. Acceso
Se agrega un enlace «Buscar trabajadores» en el punto de navegación que use el proyecto para el resto de pantallas autenticadas; si no existe una navegación común, se enlaza desde la página de inicio. Se resuelve al implementar, sin cambiar la arquitectura.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API | Endpoint sin cambio de forma; `ApiResponse<PageResponse<...>>`, 401 y 400 ya cubiertos; `EnvelopeCoverageTest` y la prueba de contrato de perfiles siguen válidos |
| Privacidad (`job-seeker-profiles`, `job-applications`) | Nombre recortado en backend; sin teléfono, documento, dirección ni id; contacto solo por postulación |
| `docs/frontend_conventions.md` | Carpeta propia, archivos separados, estados de carga y error, reutilización de `shared/ui` |
| Lógica de negocio con prueba | `displayName` y `search` con prueba unitaria en `JobSeekerProfileServiceTest` |
| Frontend lee el sobre solo en `ApiHttpService` | La página no toca el sobre; usa el servicio |
| Consultas con parámetros opcionales | Sin cambios en la consulta; la prueba con PostgreSQL real existente cubre `q` ausente, vacío y presente |

Sin desviaciones.

## Risks / Trade-offs

- [Nombres compuestos recortados de forma imprecisa («Juan C.»)] → Aceptado: protege más de lo necesario y no revela datos; documentado.
- [Cambiar el contenido de `fullName` podría afectar a quien lo consuma como nombre completo] → Solo lo usa la búsqueda de perfiles; se revisan frontend, `docs/api.md` y `scripts/e2e-api.ps1` en las tareas.
- [Dos personas con el mismo nombre recortado] → Aceptable: la tarjeta no es un identificador y el contacto no existe desde aquí.

## Migration Plan

Sin migración de datos ni variables de entorno. Despliegue conjunto de backend y frontend; el rollback es revertir el change, porque no hay cambios de esquema.
