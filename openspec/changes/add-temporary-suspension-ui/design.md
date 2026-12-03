# Design

## Context

`/admin/users` suspende desde `suspend(account)` con `ActionDialogService` (motivo obligatorio, botón destructivo, toast), pero `AdminApiService.suspendAccount(id, reason)` fija `suspendedUntil: null`. El backend ya valida la fecha (`SUSPENSION_END_INVALID` en el servicio y `@Future` en `SuspendAccountRequest`) y `AdminAccount.suspendedUntil` ya llega del listado y de la respuesta de suspender. `/admin/reports` ya tiene un campo propio en el diálogo (`body` con `let-busy`, `canConfirm`) para una fecha libre. Ver proposal.md (Why).

## Goals / Non-Goals

**Goals:**
- Elegir la duración al suspender y mostrar el tipo y el fin en el listado, con el diálogo y el toast existentes.
- No tocar el backend ni el contrato.

**Non-Goals:**
- Unificar con el campo de fecha libre de `/admin/reports`.
- Un componente de duración reutilizable: se extrae cuando #17 o `/admin/reports` lo necesiten.

## Decisions

1. **Un `<select>` «Duración» en el `body` del diálogo**, con un `<ng-template #durationFields let-busy="busy">` en el nivel superior de la plantilla (convención del proyecto: nunca dentro de `@if/@case`). Opciones: `PERMANENT`, `1`, `7`, `30` (días). *Alternativa descartada:* botones de radio; cuatro opciones fijas caben en un `select` y es lo que usa `/admin/reports`.
2. **Estado en una señal `duration`** del componente, reiniciada a «Permanente» en cada `suspend()` (el mismo patrón que `resolveAction` y `suspensionEnd` de reportes), de modo que la duración no pasa de una cuenta a otra.
3. **La fecha se calcula dentro de `run`**, no al abrir: `new Date(Date.now() + días × 86 400 000).toISOString()`. Evita enviar una fecha desfasada si el diálogo estuvo abierto mucho tiempo, y no necesita `canConfirm` porque ninguna opción puede producir una fecha pasada. *Alternativa descartada:* calcularla al elegir la opción.
4. **`suspendAccount(id, reason, suspendedUntil: string | null = null)`** envía el cuerpo con ambos campos. El valor por defecto conserva a quien llame con dos argumentos.
5. **El toast depende de la duración elegida**, por lo que `successMessage` lee la señal: «… de forma permanente.» o «… por N días.» («por 1 día.» en singular).
6. **El listado** agrega, bajo el «Motivo actual», una línea condicionada a `status === 'SUSPENDED'`: «Suspendida hasta {{ fecha | date: 'medium' }}» o «Suspensión permanente». Se usa el `DatePipe` como el resto del proyecto (`'medium'`, zona horaria local). El texto no se crea con una señal propia: sale de la cuenta, que el diálogo ya reemplaza con la respuesta del servidor.
7. **Sin cambios de backend.** Una duración nunca produce una fecha pasada, así que no se llega a `SUSPENSION_END_INVALID`; si el reloj del navegador estuviera muy atrasado y el servidor la rechazara, el error aparece en el diálogo, que sigue abierto (comportamiento ya cubierto).

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Modal y toast compartidos (config.yaml, #40 y #41) | `ActionDialogService.open` con `body` y `reason`; resultado por toast; ningún mensaje fijo. |
| Errores dentro del diálogo, texto conservado (puntos 12 y 13) | El error de la operación queda junto a los botones; el motivo y la duración se conservan al reintentar. |
| `finalize()` en cada llamada (punto 12) | Lo aplica el diálogo; el listado no agrega llamadas. |
| `@ViewChild` del `TemplateRef` en el nivel superior | `durationFields` fuera de cualquier `@if`. |
| Comprobación `check:feedback` | `admin/pages/users` ya está cubierta: la pantalla no agrega `<textarea` ni señales de mensaje. |
| Prettier para HTML/CSS (config.yaml) | `npm run format` y `format:check` en la sección de tareas. |
| Contrato de la API | Sin endpoints nuevos; el cuerpo de `PATCH /admin/accounts/{id}/suspension` ya admite `suspendedUntil`. |

## Risks / Trade-offs

- **Reloj del navegador desfasado** → la fecha podría quedar demasiado corta o rechazarse: el servidor la valida y el diálogo muestra el error; no se mitiga en el cliente.
- **Dos controles para lo mismo** (`/admin/users` con duraciones y `/admin/reports` con fecha libre) → documentado en el proposal; se unifican en un change aparte si hace falta.
- **Zona horaria al mostrar el fin** → `DatePipe` usa la del navegador; el valor viaja siempre en UTC.
