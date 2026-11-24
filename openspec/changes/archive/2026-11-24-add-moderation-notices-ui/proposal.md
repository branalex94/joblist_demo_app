# Proposal

## Why

La sección 8H exige que la persona conozca por qué se removió su publicación, se suspendió su cuenta o se resolvió su reporte. El backend ya guarda avisos (`ModerationNotice`) y los expone en `GET /api/notifications/mine`, pero hoy el frontend solo muestra los cinco más recientes en el dashboard, sin distinguir nuevos de leídos: `readAt` existe en la entidad y ningún endpoint lo escribe. Tampoco hay dónde ver el historial completo ni una señal en la navegación de que hay algo nuevo.

## What Changes

- Una pantalla propia «Mis avisos» (`/notices`) con todos los avisos paginados: qué pasó (rótulo en español según el objetivo y la acción), el motivo, la fecha, si es nuevo o leído y, para avisos de ofertas, un enlace a «Mis ofertas».
- Marcar avisos como leídos: uno solo (al abrirlo desde la pantalla) o todos a la vez.
- Un indicador de avisos sin leer en la cabecera global, con un enlace «Avisos».
- La sección de avisos del dashboard distingue nuevos de leídos, muestra los rótulos en español y enlaza a `/notices`.
- «Mis ofertas» (`/my-offers`) **no cambia**: el estado (`Rechazada`, `Oculta`, `Cerrada`) ya dice la acción y `reviewReason` ya muestra el motivo; el historial y el enlace cruzado viven en `/notices`.

### Endpoints (todos cumplen el contrato de la API: sobre `ApiResponse<T>`, errores con `code` estable)

| Método y ruta | Cambio | Resultado |
|---|---|---|
| `GET /notifications/mine` | Sin cambios | `200` página de avisos |
| `GET /notifications/mine/unread-count` | Nuevo | `200` con `data` `{ count }` |
| `PATCH /notifications/{id}/read` | Nuevo | `200` con el aviso (`readAt` fijado); idempotente |
| `PATCH /notifications/mine/read` | Nuevo | `200` con `data` nulo; marca todos los propios |

Errores nuevos: `NOTICE_NOT_FOUND` (`404`, también cuando el aviso es de otra persona).

### Estándares que aplican

- Contrato de la API (`api-contract`): los tres endpoints nuevos lo cumplen sin apartarse; no se modifica.
- `docs/frontend_conventions.md`: pantalla standalone con `.ts`, `.html` y `.scss` separados, `finalize()` en cada llamada (punto 12), estados de carga con texto contextual (punto 11).
- Patrones existentes que se reutilizan: `PageResponse`/`PageRequests.resolve`, `ApiHttpService`, `app-card`, `app-badge`, `app-loading-state`, `app-error-state`, rótulos en `core/*/…-labels.ts`.
- Este change no define ni modifica estándares.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: marcar avisos como leídos, conteo de no leídos y la pantalla «Mis avisos».
- `home-dashboards`: la sección de avisos del dashboard distingue nuevos de leídos y enlaza a `/notices`; la cabecera global muestra «Avisos» con su indicador.

## Impact

- Backend: `ModerationNoticeController` (tres endpoints), `ModerationService` (casos de uso con pertenencia verificada), `ModerationNoticeRepository` (conteo y marcado en lote), `ModerationNotice.markRead`, `ErrorCode.NOTICE_NOT_FOUND`. Sin migraciones: `read_at` ya existe.
- Frontend: `core/moderation/notices-api.service.ts` y su spec, un servicio de avisos sin leer para el indicador, `core/moderation/notice-labels.ts`, página `features/notices/pages/notices`, `app-header`, `user-notices-section`, ruta `/notices`.
- Documentación y scripts: `docs/api.md` (tabla de endpoints y catálogo de errores) y `scripts/e2e-api.ps1`.
- No afecta `api-contract` ni otros endpoints.

## Configuración para producción

No requiere. Si más adelante se avisa también por SMS o WhatsApp, se reutilizaría el proveedor de mensajería (`add-sms-verification-provider`).

## Fuera de alcance

- Mostrar el aviso de suspensión a quien no puede iniciar sesión. Hoy el login de una cuenta suspendida responde `INVALID_CREDENTIALS`. Revelar la suspensión exige validar la contraseña antes de decirlo (para no exponer qué teléfonos están registrados o suspendidos) y es el mismo problema de «cómo apela quien está suspendido sin sesión». **Decisión: se pospone a `add-appeal-ui` (#25, Ola 6)**, que lo diseñará una sola vez.
- Avisos por SMS o WhatsApp, borrar avisos y notificaciones en tiempo real.
- Rotular los avisos de apelación (`APPEAL_*`): llegan con un rótulo genérico hasta `add-appeal-ui`.
