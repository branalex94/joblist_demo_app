# Proposal

> **Alcance a futuro.** Este change es solo `proposal.md`: fija la intención y deja decisiones pendientes con recomendación. No tiene specs, diseño ni tareas. Se desarrolla con `/opsx:propose add-list-pagination-and-filters` cuando llegue su turno.

## Why

A medida que la plataforma crece, revisar listados en moderación se vuelve tedioso: hay que recorrer a mano todas las cuentas, todos los reportes o todas las solicitudes de verificación para encontrar una. El problema no está en el servidor: **desde `standardize-api-responses` toda colección ya llega paginada** y con un orden por defecto. El problema está en la interfaz y en los filtros:

- **Nueve listados cargan la colección completa.** `ApiHttpService.getAllPages` pide páginas de 100 en cadena (hasta 50 peticiones, es decir 5.000 elementos, y ahí se detiene) y la pantalla pinta todas las filas. Son las cuentas, los reportes, las ofertas y las verificaciones de moderación, las categorías, «Mis ofertas», «Mis postulaciones» y las postulaciones recibidas.
- **Casi no hay filtros.** Las ofertas y las verificaciones de moderación filtran solo por un estado fijo; «Mis ofertas» filtra por estado **en el cliente**, sobre la lista completa que ya descargó; cuentas y reportes no filtran por nada. No se puede buscar una cuenta por nombre o teléfono.
- **La paginación que existe está repetida.** Tres pantallas ya paginan en la interfaz (avisos, búsqueda pública de ofertas y búsqueda de trabajadores), pero cada una trae su propio bloque «Anterior · Página X de Y · Siguiente»; no hay un componente compartido.

## What Changes

- **Un componente de paginación compartido** que reemplaza los tres bloques repetidos y se usa en todo listado: anterior y siguiente, «Página X de Y», el total de resultados y los estados deshabilitados, accesible por teclado y con `aria-label`.
- **Los nueve listados dejan de cargar todo** y piden una página a la vez (20 por defecto, máximo 100 como hoy).
- **Filtros en el servidor, no en el cliente**, para que filtrar funcione sobre toda la colección y no sobre la página cargada. Cada filtro es un parámetro opcional y aditivo: un valor desconocido responde `400 INVALID_PARAMETER`.
- **El estado del listado (página y filtros) vive en la URL**, de modo que recargar, volver atrás o compartir un enlace conserve lo que se estaba viendo. Cambiar un filtro vuelve a la primera página.
- **Estados claros:** cargando por página con texto contextual, error junto al listado y «sin resultados» que, si hay filtros activos, ofrece quitarlos.
- **`getAllPages` queda solo para los catálogos pequeños** que alimentan selectores (por ejemplo, las categorías activas), y se documenta ese límite.

### Listados y filtros previstos

| Pantalla | Endpoint | Hoy | Propuesta |
|---|---|---|---|
| `/admin/users` | `GET /admin/accounts` | Todo, sin filtros | Paginado; `q` (nombre o teléfono), `status`, `role` |
| `/admin/reports` | `GET /admin/reports` | Todo, sin filtros | Paginado; `targetType`, `category` |
| `/admin/offers` | `GET /admin/offers` | Todo, por estado | Paginado; además `type` y `q` |
| `/admin/company-verifications` | `GET /admin/company-verifications` | Todo, por estado | Paginado; además `q` (empresa o NIT) |
| `/admin/categories` | `GET /admin/categories` | Todo | Paginado; `active` |
| `/my-offers` | `GET /offers/mine` | Todo, estado en el cliente | Paginado; `status` y `type` en el servidor |
| `/my-applications` | `GET /applications/mine` | Todo | Paginado; `status` (ya admite `offerId`) |
| `/offers/{id}/applications` | `GET /offers/{id}/applications` | Todo | Paginado; `status` |
| `/notices`, `/offers`, `/workers` | ya paginan | Bloque propio | Adoptan el componente compartido |

Los filtros nuevos no cambian la forma de las respuestas, el orden por defecto ni la lista blanca de `sort`: son parámetros opcionales que se suman, de modo que un frontend viejo contra el backend nuevo sigue funcionando.

### Estándares que aplican, definen o modifican

- **Contrato de la API (`api-contract`) — se amplía.** La paginación, el orden por defecto y el `sort` con lista blanca ya están. Se agrega el requisito de que **todo listado declare sus filtros** y que un filtro con valor inválido sea `400 INVALID_PARAMETER`, nunca `500`.
- **Parámetros opcionales hacia PostgreSQL.** Cada consulta con filtros sigue la regla del proyecto: sin parámetros opcionales con tipo indefinido. El código ya tiene un idioma para esto (`JobOfferRepository.searchPublic`: cadena vacía en lugar de nulo y parámetros tipados); se reutiliza y cada listado se prueba contra PostgreSQL real con cada filtro ausente, vacío y presente.
- **`docs/frontend_conventions.md` — patrón nuevo que este change define:** el componente de paginación, el estado en la URL, el reinicio a la primera página y el «sin resultados con filtros». Se documenta como estándar y se aplica a todos los listados del alcance.
- **Tamaño máximo de página** (`spring.data.web.pageable.max-page-size=100`): no cambia.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `api-contract`: los filtros de un listado se declaran y un valor inválido es `400 INVALID_PARAMETER`.
- `moderation`: las cuentas y los reportes de moderación paginan y filtran.
- `user-auth`: la lista de verificaciones de empresa pagina y busca.
- `job-offers`: las ofertas de moderación y «Mis ofertas» paginan y filtran en el servidor.
- `job-applications`: «Mis postulaciones» y las postulaciones recibidas paginan y filtran.

## Impact

- Backend: los controladores y repositorios de esos listados ganan filtros opcionales (`AdminAccountController`, `AdminModerationController`, `AdminOfferReviewController`, `AdminCompanyVerificationController`, `AdminOfferCategoryController`, `OfferController`, `JobApplicationController` y el listado de postulaciones recibidas) y las pruebas de contrato y de repositorio de cada uno.
- Frontend: el componente compartido en `shared/ui`, `ApiHttpService` y los servicios de `core/*` (`getAllPages` pasa a pedir una página con sus filtros), y las nueve pantallas con sus specs; las tres que ya paginan adoptan el componente.
- Documentación y scripts: `docs/api.md` (filtros de cada listado), `docs/frontend_conventions.md` (el patrón nuevo) y `scripts/e2e-api.ps1` (los filtros nuevos).
- Relaciones: sin dependencias duras. Conviene **antes** de `add-admin-moderation-history-ui` (#18), `add-admin-appeals-ui` (#26) y `add-owner-offer-detail` (#35), que traen listados nuevos y deberían nacer con el componente compartido; y se coordina con `localize-domain-labels` (#30), porque los filtros por estado y por rol muestran esos rótulos.

## Configuración para producción

No requiere.

## Fuera de alcance

- **Desplazamiento infinito, ordenar por columnas desde la interfaz y exportar a CSV:** otro nivel de interacción que no se necesita para encontrar algo.
- **Búsqueda de texto completo o con un motor aparte:** los filtros de texto son búsquedas por coincidencia parcial sobre pocos campos.
- **Filtros guardados o por usuario.**
- **El historial de moderación** (`GET /admin/actions`) y la cola de apelaciones: tienen su propio change (#18 y #26); este solo les deja el componente compartido.

## Decisiones pendientes

Ninguna está resuelta con quien decide el producto; cada una lleva la recomendación con la que se partiría.

1. **Qué pantallas primero.** Todo en un solo change es grande. Recomendación: partirlo en dos al proponerlo: (a) el componente compartido más los listados de moderación (cuentas, reportes, verificaciones, ofertas), que es donde duele hoy; (b) los listados personales («Mis ofertas», «Mis postulaciones», postulaciones recibidas) y las categorías.
2. **Tamaño de página.** Recomendación: 20 por defecto con selector de 10, 20 y 50; el máximo del servidor sigue en 100.
3. **Búsqueda de texto en cuentas.** Por nombre o teléfono. El teléfono ya lo ve moderación en ese listado, pero `docs/TODO.md` ya anota quitarlo de `GET /admin/accounts`: conviene decidir primero si buscar por teléfono (que lo exige) o solo por nombre. Recomendación: buscar por ambos mientras moderación siga viéndolo, y retirar la búsqueda por teléfono si se quita el campo.
4. **Cómo se escribe el filtro de texto.** Recomendación: mínimo de 2 caracteres, recortado, con una pausa antes de pedir al escribir, igual que las búsquedas que ya existen. El `LIKE '%...%'` no usa un índice normal; con el volumen del piloto no importa, y un índice por trigramas queda como migración aparte si crece.
5. **Estado en la URL.** Recomendación: sí, con nombres de parámetro iguales en todas las pantallas (`page`, `status`, `q`, …), alineados con los del API.
6. **Qué pasa al pedir una página que ya no existe** (por ejemplo, tras resolver el último reporte de la última página). Recomendación: la interfaz vuelve a la última página con resultados en lugar de mostrar una lista vacía.
