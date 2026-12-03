# Proposal

> **Primera de dos partes.** `unify-action-feedback` (#41) migra al modal y al toast las **pantallas de moderación**. La parte personal (Mis ofertas, cuenta, perfil, publicar, solicitud de verificación, registro, reportar y postulaciones recibidas) es `unify-personal-action-feedback`, que depende de este change. Es solo frontend: no cambia ningún endpoint.
>
> **Depende de `add-action-dialogs` (#40)**, ya archivado: el modal (`ActionDialogService`), el toast (`ToastService`, `app-toast-host`) y el spec `action-feedback` existen. La decisión (modal para pedir y confirmar, toast para informar el resultado) está en `openspec/config.yaml`.

## Why

Mientras el patrón decidido no se aplique a lo que ya existe, el proyecto convive con dos formas de hacer lo mismo y cada pantalla nueva tiene que elegir una. En moderación hay **tres maneras de pedir un motivo** y **una señal `message` de resultado por pantalla**:

- `/admin/reports`: un `textarea` compartido arriba («Motivo de resolución») que se aplica a la fila sobre la que se pulse «Resolver» o «Descartar». Un motivo escrito para un reporte puede aplicarse a otro.
- `/admin/offers`: un formulario inline dentro de cada tarjeta, con `pendingAction`, `reason` y `formMessage` por pantalla.
- `/admin/company-verifications`: un `textarea` inline por solicitud (el motivo opcional al aprobar y obligatorio al rechazar y revocar) y una confirmación inline de la revocación (`confirmingId`).
- `/admin/categories`: renombrar con `window.prompt`, desactivar sin confirmar y un `message` que mezcla el error de carga con el resultado.

Los cuatro resultados se informan con un mensaje fijo de la página («Reporte actualizado.», «Decisión registrada.», «Empresa aprobada.»…) que se queda hasta la siguiente acción. La persona no sabe sobre qué registro actúa ni si funcionó, y cada change que agrega una acción tiene que volver a decidir cómo se hace: #16, #26 y #38 traen acciones nuevas sobre estas mismas pantallas.

## What Changes

- **Las acciones de moderación pasan al modal compartido:**

| Pantalla | Acciones | Hoy | Después |
|---|---|---|---|
| `/admin/reports` | Resolver (con acción opcional sobre el objetivo) y descartar un reporte | `textarea` compartido arriba, selector de acción y fecha en la fila | Un modal por acción: «Resolver el reporte de …» con la acción y la fecha de fin como campos propios y el motivo; «Descartar el reporte de …» con el motivo |
| `/admin/offers` | Aprobar, rechazar, ocultar, restaurar, cerrar | Formulario inline en la tarjeta | Modal con el motivo obligatorio (el aviso de cerrar pasa a la consecuencia del modal) |
| `/admin/company-verifications` | Aprobar, rechazar, revocar | Motivo inline por solicitud y confirmación inline de la revocación | Modal con el motivo: opcional al aprobar, obligatorio al rechazar y al revocar |
| `/admin/categories` | Renombrar, desactivar | `window.prompt` y sin confirmación | Modal: renombrar con el nombre como campo propio; desactivar como confirmación sin motivo |

- **Los resultados pasan al toast.** El éxito de cada acción lo informa el diálogo; crear una categoría, que es un formulario y no una acción sobre un registro, informa su éxito con el toast y su error junto al botón de envío. Los fallos que hoy cierran la acción con «ya no está pendiente» o «ya no estaba vigente» (el registro lo cambió otra persona) se informan con un toast informativo y la fila sale de la lista.
- **Se elimina lo anterior:** el `textarea` compartido y `reasonError` de reportes; `pendingAction`, `reason`, `formMessage`, `submittingOfferId` y `actionError` de ofertas; `reasons`, `reasonMissingId`, `confirmingId`, `revokeError` y sus indicadores de verificaciones; el `window.prompt` y las señales `message` de resultado de las cuatro pantallas, junto con los estilos que solo ellos usaban. Las pruebas de cada flujo pasan a ejercitar el modal y el toast.
- **Se protege contra el regreso al patrón anterior:** una comprobación automática, parte de `npm test`, que hace fallar el build si una pantalla de las migradas vuelve a pedir un motivo con un `<textarea` fuera de un diálogo o a informar un resultado con una señal `message` o `success`. `unify-personal-action-feedback` amplía su lista a las pantallas que migra.

### Qué se queda en la pantalla (no pasa al toast)

Lo que ya fija `openspec/config.yaml`: el error de carga de un listado (`app-error-state`), los estados de carga, los errores de campo y el contenido persistente. Aquí concretamente: el error de carga de reportes, ofertas, verificaciones y categorías (hoy `/admin/reports`, `/admin/company-verifications` y `/admin/categories` lo guardan en la misma señal `message` que el resultado: se separan), el resultado de abrir el contacto de un reporte (teléfono y enlace de WhatsApp, que la persona debe poder releer) y su error junto al botón.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: el panel de reportes, la resolución de un reporte, el panel de ofertas y la administración de categorías en la interfaz.
- `user-auth`: la revisión y la revocación de una verificación de empresa en la interfaz.
- `action-feedback`: el requisito de que las pantallas de acciones no vuelvan al patrón anterior y la comprobación que lo hace cumplir.

## Impact

- **Solo frontend; ningún endpoint cambia.** No hay impacto en `docs/api.md`, en `scripts/e2e-api.ps1` ni en la configuración de producción.
- Frontend: las cuatro pantallas de `features/admin/pages/{reports,offers,company-verifications,categories}`, sus specs y la comprobación nueva. La parte más pesada son las pruebas: cada flujo se prueba hoy contra un campo inline y un mensaje de la página.
- Documentación: `docs/frontend_conventions.md` (el punto 14: ejemplo de campos propios y la comprobación) y el catálogo de `/design-guide` si se agrega una variante.
- `docs/orden-de-implementacion.md` y `openspec/config.yaml`: #41 pasa a ser dos changes y el patrón anterior sigue vigente solo en las pantallas personales.
- Relaciones: **depende de `add-action-dialogs` (#40) ✅**. Toca las mismas pantallas que `add-list-pagination-and-filters` (#39): **no se hacen en paralelo**; este change va primero, porque cambiar las acciones simplifica las tarjetas que luego se paginan. Conviene antes de `add-temporary-suspension-ui` (#16), `add-admin-appeals-ui` (#26) y `add-company-verification-documents` (#38). Se coordina con `localize-domain-labels` (#30), que cambia los textos de varias de estas pantallas.
- **API del diálogo:** `ActionDialogService.open(config)` ya admite `body` (campos propios, enlazados con `let-busy="busy"`) y `canConfirm`, que alcanzan para el selector de acción y la fecha de «Resolver». No se espera cambiarla; si el diseño encuentra un hueco, se corrige en este change.

### Estándares que aplican, definen o modifican

- **`docs/frontend_conventions.md` (punto 14) y `openspec/config.yaml`:** este change aplica el patrón que #40 define; no define uno nuevo. Define la comprobación que lo hace cumplir, que se documenta en el spec `action-feedback` y en el punto 14.
- **Puntos 11, 12 y 13 de las convenciones** dentro de cada diálogo: texto contextual, `finalize()` en cada llamada y errores del campo bajo el campo y el general junto a los botones. Las pantallas que se toquen y los incumplan se corrigen aquí (hoy `admin/categories` apaga sus indicadores en `complete`, no con `finalize()`).
- **Accesibilidad:** los resultados se anuncian por `role="status"` o `role="alert"` y ninguna acción pierde el foco al cerrarse su diálogo.
- No modifica el contrato de la API.

## Fuera de alcance

- **Las pantallas personales:** `unify-personal-action-feedback`.
- **Construir el modal y el toast:** es `add-action-dialogs` (#40).
- **Agregar acciones nuevas o cambiar cuándo un motivo es obligatorio:** cada acción conserva su regla; cambia dónde y cómo se pide y se informa.
- **Reactivar una categoría:** no existe el endpoint.
- **Mostrar con toast los errores inesperados de cualquier petición de forma global** (desde el interceptor).
- **Reescribir los textos**, salvo lo necesario para que lean bien como toast o como título de un diálogo. Los rótulos de dominio son de `localize-domain-labels` (#30).
- **Deshacer una acción.**

## Decisiones tomadas

1. **Se parte en dos:** moderación aquí y lo personal en `unify-personal-action-feedback` (confirmado con quien decide).
2. **Renombrar una categoría pasa a un modal con su campo.** El `proposal` anterior lo daba por edición en su sitio, pero el código usa `window.prompt`, que no se puede estilizar, no muestra errores y no devuelve el foco. Desactivar, que no se puede deshacer, pide una confirmación sin motivo.
3. **La comprobación contra el regreso al patrón anterior es una prueba automática**, no una regla de revisión (ver `design.md` para el mecanismo).
