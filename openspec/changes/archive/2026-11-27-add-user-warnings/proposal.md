# Proposal

## Why

Entre las acciones del moderador (sección 8E) está «advertir a usuarios», pero hoy solo existen suspender y restaurar cuentas. Una advertencia es la sanción más leve y deja constancia antes de suspender; además, es el primer escalón de la escalera de `add-automatic-temporary-suspension` (#17), que la reutilizará.

Este change es solo **el evento**: advertir, dejar constancia, avisar y contar. El nivel de sanción y si una advertencia manual cuenta como escalón son de #17.

## What Changes

- **Nueva acción `WARN` sobre una cuenta:** `POST /admin/accounts/{id}/warnings` con motivo obligatorio. Responde `201` con la acción registrada. La aplican `ADMIN` y `MODERATOR`.
- **Al advertir, en una sola transacción:** se registra la acción `WARN` en el historial de moderación y la persona recibe un aviso (`USER` / `WARN`) con el motivo, que ve en «Mis avisos».
- **Una sola fuente de la verdad:** las advertencias de una cuenta son las acciones `WARN` de su historial. El listado de cuentas muestra `warningCount`, que se cuenta desde ese historial, sin columna nueva ni migración.
- **Pantalla de cuentas:** cada cuenta muestra «Advertencias: N» y ofrece «Advertir», con el motivo que la página ya pide para suspender y restaurar.
- **Quién se protege:** solo un administrador advierte a otro administrador (nuevo código `ADMIN_WARNING_FORBIDDEN`, `403`). La regla de «última cuenta administradora activa» es de la suspensión y no aplica a una advertencia.
- **El listado de cuentas pasa a `moderation`:** `GET /admin/accounts` conserva su ruta y su objeto (con `warningCount` nuevo), pero lo sirve el módulo de moderación, porque el conteo es de moderación y `auth` no puede depender de él.

### Endpoints (cumplen el contrato de la API: sobre `ApiResponse<T>`, errores con `code` estable)

| Método y ruta | Cambio | Resultado |
|---|---|---|
| `POST /admin/accounts/{id}/warnings` | Nuevo | `201` con la acción `WARN` registrada |
| `GET /admin/accounts` | Cada cuenta gana `warningCount` | `200` página de cuentas, como hasta ahora |
| `PATCH /admin/accounts/{id}/suspension` y `PATCH /admin/accounts/{id}/restore` | Su cuenta gana `warningCount` (mismo objeto que el listado) | `200`, como hasta ahora |

Errores nuevos: `ADMIN_WARNING_FORBIDDEN` (`403`). Los demás reutilizan el catálogo: `401 UNAUTHENTICATED`, `403 ACCESS_DENIED`, `404 ACCOUNT_NOT_FOUND`, `400 VALIDATION_FAILED` (motivo vacío o demasiado largo) y `400 INVALID_PARAMETER` (identificador no numérico).

### Estándares que aplican

- Contrato de la API (`api-contract`): `POST` que crea responde `201` con el recurso y el sobre completo; las cuentas se siguen paginando en la base con orden por defecto `id`; el código nuevo está en el catálogo (`ErrorCode` y `docs/api.md`).
- Dependencia entre módulos: `moderation` conoce `auth`, no al revés. Por eso el listado de cuentas se mueve a `moderation` y no se introduce un patrón nuevo (puertos o interfaces entre módulos).
- `docs/frontend_conventions.md`: `finalize()` en cada llamada (punto 12), errores de campo bajo el campo y el general junto a la acción (punto 13). La pantalla de cuentas hoy los incumple y se corrige en este change, porque se toca.
- Este change no define ni modifica estándares.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: advertir a una cuenta, el aviso y el registro, el conteo de advertencias en la cuenta, la protección de administradores y la pantalla de cuentas.

## Impact

- Backend: `ModerationService` (advertir), `AdminModerationController` (el `POST`), `ModerationActionRepository` (conteos desde el historial), `AccountManagementResponse` (`warningCount`), `ErrorCode.ADMIN_WARNING_FORBIDDEN`. El listado de cuentas (`AdminAccountController` y `AccountAdministrationService`) pasa de `auth` a `moderation` sin cambiar su ruta.
- Frontend: `AdminApiService` y `AdminAccount` (`warningCount`, `warnAccount`), `admin-users-page`, y el rótulo `USER` / `WARN` en `core/moderation/notice-labels.ts`.
- Documentación y scripts: `docs/api.md` (el endpoint, `warningCount` y el código nuevo), `docs/TODO.md` y `scripts/e2e-api.ps1`.
- Debe implementarse antes de `add-automatic-temporary-suspension`, que reutiliza la acción `WARN`.

## Configuración para producción

No requiere. Sin migraciones: las advertencias son filas de `moderation_actions`.

## Fuera de alcance

- **El nivel de sanción y si una advertencia manual cuenta como escalón:** son de `add-automatic-temporary-suspension` (#17), que define la escalera y el nivel de cada cuenta.
- **Advertir al resolver un reporte** (una acción `WARN` junto a `SUSPEND` en el panel de reportes): se anota en `docs/TODO.md` como mejora.
- **Exigir que la persona confirme que leyó la advertencia, o mostrar al moderador si la leyó:** no se pide ni se bloquea nada; el aviso ya guarda su fecha de lectura (`readAt`) para quien lo quiera usar después.
- **Un índice sobre el historial:** el conteo por página es trivial con el volumen del piloto; el índice por tipo y objetivo lo traería `add-admin-moderation-history-ui` (#18), que filtra el historial por tipo de objetivo.
