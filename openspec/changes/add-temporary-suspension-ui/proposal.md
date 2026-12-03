# Proposal

## Why

La sección 8E distingue suspensión temporal y permanente. El backend ya soporta las dos (`suspendedUntil` en `PATCH /admin/accounts/{id}/suspension`, validado como fecha futura con `SUSPENSION_END_INVALID`, y `suspendedUntil` ya viaja en `AdminAccount`), pero `/admin/users` siempre envía `suspendedUntil: null`: toda suspensión desde esa pantalla es permanente y el listado no dice hasta cuándo dura una suspensión temporal. Es un cambio **solo de frontend**.

## What Changes

- **El diálogo «Suspender a <nombre>» ofrece la duración** como campo propio, junto al motivo: «Permanente» (por defecto), «1 día», «7 días» y «30 días». La fecha de fin se calcula al confirmar (ahora más N×24 horas) y se envía en ISO-8601 UTC; «Permanente» envía `null`. **Decisión confirmada con quien decide: duraciones predefinidas, sin fecha libre.**
- **El listado de cuentas muestra el tipo de suspensión** en cada cuenta suspendida: «Suspendida hasta el <fecha y hora>» o «Suspensión permanente», junto al motivo actual que ya muestra.
- **El resultado se informa con un toast** que dice la duración: «Se suspendió a <nombre> por 7 días.» o «Se suspendió a <nombre> de forma permanente.» (el patrón de #40 y #41; no se agrega ningún mensaje fijo).
- **`suspendAccount` del servicio de administración recibe la fecha de fin** (opcional; sin ella, permanente) en lugar de enviar siempre `null`.
- Se corrige el proposal anterior: **el backend no cambia.** La validación de que la fecha sea futura y `suspendedUntil` en `AccountManagementResponse` ya existen y están documentados en `docs/api.md`.

### Qué no cambia

- **`/admin/reports`** conserva su campo de fecha libre («Suspendida hasta», vacío = permanente) al resolver un reporte de una cuenta. Las dos pantallas quedan con controles distintos para lo mismo; unificarlas (por ejemplo con un componente compartido que ofrezca las duraciones y «Otra fecha…») es una mejora posible, fuera de este change.
- La reactivación al vencer una suspensión temporal ya ocurre en el dominio (`UserAccount`); la pantalla no necesita lógica propia.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: la suspensión desde la pantalla de cuentas y la información de suspensión que muestra el listado.

## Impact

- Frontend: `admin-users-page` (componente, plantilla, estilos y spec) y `AdminApiService.suspendAccount` (con su spec). Sin cambios en `docs/api.md` (el endpoint ya documenta `suspendedUntil`), ni en `scripts/e2e-api.ps1`, ni en el backend.
- Documentación: `docs/orden-de-implementacion.md` (estado del #16 y su «duda abierta» resuelta) y el catálogo de `/design-guide` solo si se agrega una variante del diálogo (no se prevé: el campo propio ya tiene su variante).
- Relaciones: sin dependencias duras. Va antes de `add-automatic-temporary-suspension` (#17), que puede reutilizar las mismas duraciones.

### Estándares que aplican, definen o modifican

- **`docs/frontend_conventions.md` (puntos 11 a 14) y `openspec/config.yaml`:** usa el diálogo y el toast compartidos con un campo propio (`body` y `canConfirm`); no define un patrón nuevo.
- **Puntos 12 y 13:** el error de la operación queda dentro del diálogo, junto a sus botones; el motivo y la duración se conservan tras un error.
- **Accesibilidad:** el selector de duración tiene etiqueta y se maneja con teclado; el foco vuelve a la fila de la cuenta.
- No modifica el contrato de la API.

## Fuera de alcance

- Fecha libre y la unificación con `/admin/reports`.
- Cambiar la duración o levantar una suspensión temporal antes de tiempo distinto de «Restaurar».
- La suspensión automática por reincidencia (`add-automatic-temporary-suspension`, #17).
- Cambios en el backend o en la protección de cuentas administradoras.

## Decisiones tomadas

1. **Duraciones predefinidas** (permanente, 1, 7 y 30 días), sin fecha libre.
2. **«Permanente» es la opción por defecto**, para que el comportamiento actual no cambie si la persona no toca el selector.
3. **La fecha de fin se calcula al confirmar**, no al abrir el diálogo, para que un diálogo abierto mucho rato no envíe una fecha ya vencida o más corta de lo elegido.
