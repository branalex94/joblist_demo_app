## Context

Motivación y alcance en `proposal.md`. Estado actual verificado en el código:

- `ModerationNotice` ya tiene `read_at` (nulo hasta ahora); no hace falta migración.
- Los avisos nacen en `ModerationService` (ofertas: `APPROVE`, `REJECT`, `HIDE`, `RESTORE`, `CLOSE`; cuentas: `SUSPENDED`, `RESTORED`; apelaciones: `APPEAL_*`), en `ReportService` (`SENT_TO_REVIEW`, `SUSPENDED_PERMANENT`) y en `OfferReportsCascade` (`RESOLVE`, `DISMISS` para quien reportó). `targetType` es `OFFER`, `USER`, `REPORT` o `APPEAL`.
- `GET /notifications/mine` ya pagina con `PageRequests.resolve` (orden `createdAt` descendente, lista blanca `createdAt` e `id`).
- El frontend tiene `NoticesApiService.mine(size)` y la sección `user-notices-section`, que muestra `reason || action` sin rótulos. La cabecera global es `app-header` (`MEMBER_LINKS`).
- `/my-offers` ya muestra el estado de cada oferta y su `reviewReason` como «Motivo: …».
- El login de una cuenta suspendida responde `INVALID_CREDENTIALS`; este change no lo toca (ver «Fuera de alcance» en el proposal).

## Goals / Non-Goals

**Goals:** que una persona vea todos sus avisos, sepa cuáles son nuevos y los marque como leídos; que la cabecera avise de lo no leído.

**Non-Goals:** avisar a quien no puede iniciar sesión, canales externos (SMS, WhatsApp), borrar avisos, tiempo real (sin WebSocket ni sondeo periódico).

## Decisions

### 1. Tres endpoints pequeños en lugar de filtros sobre el listado

- `GET /notifications/mine/unread-count` → `ApiResponse<UnreadNoticesResponse>` con `{ count }`.
- `PATCH /notifications/{id}/read` → `ApiResponse<ModerationNoticeResponse>`.
- `PATCH /notifications/mine/read` → `ApiResponse<Void>` con `ApiResponse.empty()`.

*Alternativa descartada:* `GET /notifications/mine?unread=true&size=1` y leer `totalElements`. Obliga a un parámetro opcional (el riesgo de nulos sin tipo en PostgreSQL que la regla de diseño pide evitar) y mezcla dos preguntas en un endpoint. El conteo dedicado usa una consulta derivada sin parámetros opcionales.

`/notifications/mine/read` y `/notifications/{id}/read` se solapan en el patrón; Spring elige el literal, y una prueba lo fija para que `mine` nunca se interprete como id.

Los ids viajan como numéricos (contrato); un id no numérico es `400 INVALID_PARAMETER` por el manejo existente de tipos de parámetro.

### 2. Pertenencia verificada en la consulta, no después

El caso de uso busca el aviso por `id` **y** destinatario (`findByIdAndRecipient_Id`). Un aviso ajeno y uno inexistente dan el mismo `404 NOTICE_NOT_FOUND`, de modo que no se puede averiguar qué ids existen. `ErrorCode.NOTICE_NOT_FOUND` es el único código nuevo.

### 3. Marcado idempotente y en lote con una sola sentencia

- `ModerationNotice.markRead(Instant now)` fija `readAt` solo si es nulo; repetir conserva la fecha original.
- Marcar todos usa una actualización masiva `UPDATE … SET read_at = :now WHERE recipient_id = :id AND read_at IS NULL` (`@Modifying`), una sola sentencia sin cargar entidades y sin parámetros opcionales. Dos pestañas marcando a la vez no se pisan: la condición `read_at IS NULL` lo impide.
- El instante sale del `Clock` inyectado, como el resto del servicio, para que las pruebas lo fijen.

### 4. Estado de «sin leer» en el frontend: un servicio con señal

`UnreadNoticesService` (`core/moderation`) guarda `count` como señal de solo lectura y se actualiza:
- al iniciar sesión o recargar con sesión (efecto sobre `SessionService.isAuthenticated`), y se pone en cero al cerrarla;
- al entrar a `/` o `/notices` (`NavigationEnd`), que es donde la persona espera ver lo nuevo;
- localmente al marcar un aviso (resta uno) o todos (cero), sin volver a pedirlo al servidor.

*Alternativa descartada:* sondeo cada N segundos. Añade carga constante para un MVP de piloto cerrado; las dos opciones (sondeo o notificaciones en tiempo real) quedan como mejora futura. Falla el conteo → `count` queda en cero y no se muestra error en la cabecera.

### 5. Rótulos en español en un archivo compartido

`core/moderation/notice-labels.ts` mapea `(targetType, action)` a un texto («Tu oferta fue rechazada», «Tu cuenta fue suspendida», «Tu reporte fue atendido»…), con un rótulo genérico «Aviso de moderación» para lo desconocido (`APPEAL_*` y acciones futuras). Lo usan la pantalla y la sección del dashboard. Sigue el patrón de `report-labels.ts` y `offer-labels.ts`, y queda como una de las fuentes que `localize-domain-labels` (#30) podrá unificar sin tocar este change.

### 6. Pantalla `/notices` y su relación con `/my-offers`

`features/notices/pages/notices` es una página standalone con `.ts`, `.html` y `.scss`, protegida por `authGuard` y dentro del layout (`shellRoutes`). Pagina de a 10 con los controles ya usados en otras listas. «Abrir» un aviso sin leer lo marca (la fila es un botón que expande el detalle y llama al endpoint); no se marca solo por cargar la página, para que ver la lista no consuma lo nuevo.

`/my-offers` **no se modifica**: el estado y el motivo que ya muestra bastan para saber qué pasó con una oferta; los avisos de ofertas enlazan a `/my-offers` en lugar de duplicar su información.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API: `ApiResponse<T>` en cada firma | Los tres endpoints declaran `ApiResponse<UnreadNoticesResponse>`, `ApiResponse<ModerationNoticeResponse>` y `ApiResponse<Void>` (`ApiResponse.empty()`); `EnvelopeCoverageTest` los recorre |
| Éxito: acción sobre recurso existente → `200` con el mismo objeto que su consulta | `PATCH /{id}/read` devuelve `ModerationNoticeResponse`, el mismo DTO que el listado |
| Acción sin resultado → `200` con `data` nulo | `PATCH /mine/read` |
| Errores con `code` estable en `ErrorCode` y `docs/api.md` | `NOTICE_NOT_FOUND` (404) con su fila en el catálogo; `ErrorCatalogDocTest` lo verifica |
| Entradas inválidas → 400, nunca 500 | id no numérico → `INVALID_PARAMETER` |
| Colecciones paginadas en base de datos con orden por defecto | `GET /mine` no cambia; los endpoints nuevos no devuelven colecciones |
| Sin parámetros opcionales hacia PostgreSQL | Conteo y marcado masivo solo reciben el id del destinatario y el instante |
| Un archivo de lógica de negocio, un archivo de prueba | `ModerationService` ya tiene `ModerationServiceTest`; `NoticeLabels`, `UnreadNoticesService` y la página nueva traen su spec |
| Frontend: `finalize()` en cada llamada (punto 12) | Marcar uno, marcar todos y cargar la lista apagan su indicador con `finalize()`; hay pruebas que simulan el error |
| Frontend: errores junto a la acción (punto 13) | El error de «Marcar todos» se muestra junto al botón |
| Frontend: estados de carga con texto contextual (punto 11) | «Cargando tus avisos…» y acciones deshabilitadas durante la solicitud |
| Reutilizar componentes y patrones (punto 7) | `app-card`, `app-badge`, `app-loading-state`, `app-error-state`, `ApiHttpService`, `PageResponse` |
| Formato de HTML/CSS/SCSS | Prettier en cada sección de tareas (`npm run format`) y `format:check` al final |

No hay desviaciones del contrato ni patrones nuevos que documentar como estándar.

## Risks / Trade-offs

- **[El indicador puede quedar desactualizado entre navegaciones]** → Se refresca al iniciar sesión, al entrar a `/` o `/notices` y al marcar; un aviso que llega mientras la persona está en otra pantalla aparece en su siguiente visita al inicio o a `/notices`. Aceptable para un piloto; el sondeo queda como mejora.
- **[Marcar masivamente sin cargar entidades]** → `@Modifying` limpia el contexto de persistencia; la prueba de integración verifica que el listado posterior ve los `readAt` nuevos.
- **[Rótulos que no cubren una acción nueva]** → El rótulo genérico evita fallar; una prueba recorre las acciones emitidas hoy por el backend y falla si alguna no tiene rótulo propio (salvo `APPEAL_*`).
- **[Dos pestañas]** → Marcar es idempotente y el conteo local puede quedar uno desfasado hasta el siguiente refresco; no hay pérdida de datos.

## Migration Plan

Sin migraciones ni configuración. Backend y frontend se despliegan juntos (el frontend usa los endpoints nuevos). Reversión: revertir ambos; los `read_at` ya fijados se ignoran sin daño.

## Open Questions

- Ninguna que cambie specs o tareas. La suspensión sin sesión queda en `add-appeal-ui` (#25).
