# Design

## Context

- `POST /api/reports` ya existe: exige cuenta activa y verificada, valida que la categoría corresponda al objetivo (`REPORT_CATEGORY_NOT_ALLOWED`), exige explicación en `OTHER` (`REPORT_EXPLANATION_REQUIRED`) y rechaza el duplicado vigente (`409 REPORT_ALREADY_OPEN`) y el reporte a la propia cuenta (`400 CANNOT_REPORT_OWN_ACCOUNT`). No impide reportar la propia oferta. Responde `201` con `{ id, targetType, targetId, category, status, createdAt }`.
- `core/moderation/report-labels.ts` (de `split-report-categories`) ya expone el tipo `ReportCategory`, `REPORT_CATEGORIES_BY_TARGET` y los rótulos en español.
- La oferta pública (`PublicOfferResponse`) y la postulación de la empresa (`EmployerApplicationResponse`) no llevan el id de la cuenta; la propia persona autora sí lo ve en `OwnOffer.authorId`.
- No hay un diálogo en `shared/ui`. Sí hay un precedente de «ocultar según la cuenta»: `ModerateOfferLinkComponent` lee `GET /me` y decide la visibilidad.
- Las pantallas del detalle y de postulaciones hoy apagan algunos indicadores en `complete` (no se tocan salvo lo que este change agrega).
- Motivación y alcance: ver `proposal.md`. Requisitos: ver `specs/`.

## Goals / Non-Goals

**Goals:**
- Que una cuenta verificada pueda reportar una oferta o a su autor desde el detalle, a un postulante desde las postulaciones recibidas y una oferta desde Mis postulaciones, con un solo componente.
- Que la interfaz nunca ofrezca reportar lo propio y explique cada error conocido del servidor.
- Que una lista con muchas filas haga una sola consulta de la cuenta.

**Non-Goals:**
- Un listado de «mis reportes» o el seguimiento de su estado (el aviso de resolución llega por las notificaciones; verlas es `add-moderation-notices-ui`).
- Reportar desde otros lugares (dashboards, búsqueda de trabajadores, perfiles) o que el backend impida reportar la propia oferta.
- Cambiar el flujo de moderación, las categorías o `POST /reports`.
- Ocultar los ids ni quitar `authorPhone` de las respuestas administrativas (anotado en `docs/TODO.md`).

## Decisions

**1. Exponer `authorId` y `applicantId` (opción A).** `PublicOfferResponse` gana `authorId` y `EmployerApplicationResponse` gana `applicantId`, ambos `long` y sin teléfono. `OfferService.publicResponse` y `JobApplicationService.employerResponse` los rellenan con `offer.getAuthor().getId()` y `application.getApplicant().getId()`; `employerResponse` sirve tanto a la lista como a `PATCH .../status`, por lo que ambas llevan el campo (un recurso, un DTO). El frontend ya conocía `authorId` en `OwnOffer`; pasa a `PublicOffer` y `OwnOffer` lo hereda.
- *Alternativa: `contextOfferId` en `POST /reports` para que el backend resuelva al autor.* No publica el id, pero cambia el contrato y la deduplicación de reportes, y no cubre al postulante.
- *Alternativa: solo reportar ofertas.* Deja sin cubrir reportar a una persona, que es la mitad del RF-025.

**2. Un componente `app-report-action` con formulario inline.** Entradas: `targetType`, `targetId`, `ownerAccountId` (la cuenta titular del objetivo: el autor para una oferta, la propia cuenta para un usuario) y `label`. Muestra uno de cuatro resultados (botón, aviso de verificación, enlace de inicio de sesión o nada) y, al pulsar, abre el formulario bajo el botón. Cada instancia guarda su propio estado (abierto, enviando, error, enviado), por lo que varias en una lista no se pisan.
- *Alternativa: un `<dialog>` nativo con `showModal()`.* Da foco y Escape gratis, pero obliga a manejar el foco y el cierre en pruebas y en una lista de filas. El panel inline es el patrón que ya usa el panel de moderación.

**3. La cuenta se consulta una vez: `ReporterAccountService`.** Un servicio en `core/moderation` (raíz) expone `state` (`loading`, `guest`, `unverified`, `verified` o `unavailable`) y `accountId` como señales. Lee `SessionService.isAuthenticated`: sin token es `guest`; con token pide `GET /me` una sola vez y comparte la respuesta; si el token cambia (cierre de sesión o nuevo inicio) vuelve a calcularse. Si `GET /me` falla el estado es `unavailable` y la acción no se ofrece (el servidor sigue siendo la autoridad). Una lista de cien postulantes hace una sola llamada. `verified` exige `phoneVerified` y estado `ACTIVE`.
- Ocultar la acción es solo comodidad: el control real lo hace el servidor (`403 VERIFIED_ACCOUNT_REQUIRED`, `400 CANNOT_REPORT_OWN_ACCOUNT`).
- Una cuenta que se verifica durante la sesión ve el aviso hasta el siguiente inicio de sesión. Se acepta: la verificación ocurre antes del primer inicio de sesión.

**4. Lógica de envío en el componente y llamada en `ReportsApiService`.** `core/moderation/reports-api.service.ts` expone `create({ targetType, targetId, category, explanation })` sobre `ApiHttpService.post` y devuelve `ReportResponse`. El componente valida antes de enviar (categoría elegida y explicación con texto si es «Otro»), envía con `finalize()` apagando `submitting`, y traduce por `ApiFailure.code`: `REPORT_ALREADY_OPEN` es un aviso informativo; `REPORT_EXPLANATION_REQUIRED` y `REPORT_CATEGORY_NOT_ALLOWED` se muestran bajo su campo con `fieldMessage`; `VERIFIED_ACCOUNT_REQUIRED`, `CANNOT_REPORT_OWN_ACCOUNT` y el resto, junto al botón.

**5. Una sola categoría inicial vacía.** El selector parte de «Elige una categoría» y no de una categoría concreta, para que el reporte no se envíe por inercia con la primera. Cambiar de categoría de «Otro» a otra quita el error de explicación.

**6. Textos fijos.** «Reporte enviado. Lo revisaremos y te avisaremos cuando se resuelva», «Ya reportaste esto y sigue en revisión», «Verifica tu cuenta para reportar», «No puedes reportar tu propia cuenta», «Indica de qué se trata», «No fue posible enviar el reporte» (sin mensaje del servidor). El contador de la explicación muestra `n / 1000`.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API (`api-contract`) | Las cuatro respuestas conservan `ApiResponse<T>`, página, orden y lista blanca de `sort`; solo ganan un campo numérico. `POST /reports` no cambia |
| Estados de carga y formularios (`frontend_conventions.md`, 12 y 13) | `submitting` y la carga de la cuenta se apagan con `finalize()`, con una prueba de error por llamada; errores de campo bajo su campo y error general junto al botón de envío, verificados en el spec del componente |
| Tipos | Ids numéricos (`authorId`, `applicantId`, `targetId`); categorías como texto cerrado |
| Una prueba por archivo de lógica | `ReportsApiService`, `ReporterAccountService` y `ReportActionComponent` tienen la suya; los DTO, sus pruebas de servicio y de contrato |
| Formato de HTML y CSS | Prettier sobre los archivos tocados (`npm run format`) |
| Documentación | `docs/api.md` y `scripts/e2e-api.ps1` se alinean en el mismo change que modifica las respuestas |

**Endpoints modificados** (ninguno es nuevo, ninguno cambia su forma salvo un campo)
- `GET /api/offers`: `ApiResponse<Page<PublicOfferResponse>>`, orden por defecto y lista blanca de `sort` sin cambios, consulta paginada en la base de datos. Errores por contrato: `400 INVALID_PARAMETER`.
- `GET /api/offers/{offerId}`: `ApiResponse<PublicOfferResponse>`, `200`. Errores: `404 OFFER_NOT_FOUND`.
- `GET /api/offers/{offerId}/applications`: `ApiResponse<Page<EmployerApplicationResponse>>`, `200`, `appliedAt` descendente con `id` de desempate. Errores: `401 UNAUTHENTICATED`, `404 OFFER_NOT_FOUND` (la oferta no es de quien consulta), `400 INVALID_PARAMETER`.
- `PATCH /api/applications/{applicationId}/status`: `ApiResponse<EmployerApplicationResponse>`, `200`; errores sin cambios (`404 APPLICATION_NOT_FOUND`, `409 APPLICATION_STATUS_INVALID`, `400 VALIDATION_FAILED`).
- `GET /offers` con parámetros opcionales (`q`, `categoryId`, `type`, `municipality`) ya cubre la consulta con nulos: este change no la modifica, solo el DTO que devuelve.

## Risks / Trade-offs

- **[El id de la cuenta queda visible para visitantes en la oferta pública]** → no revela contacto, nombre ni dirección; ya es posible probar ids con `POST /reports`. Se anota en `docs/TODO.md` para revisar junto con la fuga de `authorPhone`.
- **[Se puede reportar la propia oferta por la API]** → la interfaz no lo ofrece; si se quiere impedirlo en el servidor, es otro change.
- **[Una cuenta recién verificada ve el aviso hasta volver a iniciar sesión]** → ver Decisión 3.
- **[Reportes repetidos con el formulario abierto en otra pestaña]** → el servidor responde `409` y la interfaz lo muestra como informativo.
- **[Muchas filas con formulario abierto en una lista larga]** → cada formulario es independiente y pequeño; no se cargan datos por fila.
- **[Un cambio de DTO sin su consumidor]** → backend y frontend se despliegan juntos; el frontend anterior ignora los campos nuevos.

## Migration Plan

1. Desplegar backend y frontend juntos; no hay migraciones.
2. Rollback: volver al despliegue anterior; los campos nuevos solo se leen en las pantallas nuevas.
