# Proposal

> **Segunda parte de `unify-action-feedback` (#41, archivado el 2026-12-03)**, que migró la moderación y creó la comprobación contra el regreso al patrón anterior (`frontend/scripts/check-action-feedback.mjs`). Este change migra las **pantallas personales** y amplía esa comprobación a ellas. Es solo frontend: no cambia ningún endpoint.
>
> Depende de #41 (la comprobación que amplía) y, a través de él, de `add-action-dialogs` (#40): el diálogo (`ActionDialogService`), el toast (`ToastService`) y el spec `action-feedback`.

## Why

Después de #41 el patrón anterior (un formulario inline para pedir el dato, una confirmación dentro de la tarjeta y un mensaje fijo de resultado) sobrevive solo en las pantallas personales. Cada pantalla nueva que las toque tendría que decidir entre dos formas de hacer lo mismo, y `openspec/config.yaml` obliga a migrar una pantalla cuando un change la toca. Hoy:

- **Tres acciones sobre un registro piden o confirman de otra manera:** cerrar una oferta propia (confirmación inline con `confirmingCloseId`), reportar (`app-report-action`, un formulario inline que se abre bajo el botón) y aceptar o rechazar una postulación recibida (un clic directo sin confirmar, aunque ninguna de las dos se puede deshacer).
- **Ocho señales de resultado distintas**, con nombres que la comprobación de #41 no detecta (`successMessage`, `outcome`, `closeError`, `error` mezclada con el resultado de una acción), repartidas en seis pantallas.
- **El resultado no sobrevive a la navegación:** al verificar el teléfono, `/register` fija «Teléfono verificado. Ya puedes iniciar sesión.» y navega a `/login`, de modo que la persona no llega a leerlo.

## What Changes

- **Las acciones sobre un registro pasan al diálogo compartido:**

| Pantalla | Acción | Hoy | Después |
|---|---|---|---|
| `/my-offers` | Cerrar una oferta propia | Confirmación inline en la tarjeta | Diálogo de confirmación «Cerrar la oferta «X»», sin motivo, de tono destructivo |
| Postulaciones recibidas | Aceptar y rechazar («No seleccionar») | Clic directo, sin confirmar | Diálogo de confirmación sin motivo para cada una (ninguna se puede deshacer y la persona postulada ve el cambio) |
| Postulaciones recibidas | «Marcar en revisión» | Clic directo con un indicador | Clic directo con un toast: es un paso intermedio y no cierra la postulación |
| `app-report-action` | Reportar una oferta o una cuenta | Formulario inline bajo el botón | Diálogo con la categoría como campo propio y la explicación como motivo (obligatoria con «Otro (indicar)») |

- **`app-report-action` conserva un marcador persistente.** Hoy, al enviar, el resultado **reemplaza al botón** y así la persona no puede reportar dos veces en la pantalla. Con el diálogo, el éxito se informa con un toast y el botón se sustituye por un marcador («Reporte enviado · en revisión»), que es contenido persistente. Un reporte ya vigente (`REPORT_ALREADY_OPEN`) se informa con un toast y el mismo marcador («Ya reportado · en revisión»). **Decisión confirmada con quien decide.**
- **Los mensajes fijos de resultado pasan al toast:**

| Pantalla | Mensaje de resultado hoy | Después |
|---|---|---|
| `/account` | «Tus cambios se guardaron.» | Toast |
| `/company-verification` | «La solicitud quedó pendiente de revisión.» | Toast; el estado «En revisión» ya queda en la pantalla |
| `/publish-offer` y edición | «La oferta quedó en estado …» con el enlace «Ver mis ofertas» | Toast; el enlace «Ver mis ofertas» queda como enlace persistente tras guardar |
| `/job-profile` | «Tu perfil laboral se guardó correctamente.» | Toast |
| `/register` | «Teléfono verificado. Ya puedes iniciar sesión.» | Toast que sobrevive a la navegación a `/login` |
| Postulaciones recibidas | Error de cambiar el estado o de consultar el teléfono, mezclado con el error de carga | Toast de error (son acciones sin diálogo) |

- **Se queda en la pantalla** el aviso de `/register` «Si puedes recibir otro código, te lo enviaremos en breve.» (se redactó para no revelar si el número existe, y la persona debe poder releerlo), el error de carga de cada pantalla, los errores de campo y los errores del envío de un formulario junto a su botón (punto 13).
- **El diálogo admite un motivo cuya obligatoriedad depende de un campo propio.** Reportar exige la explicación solo con la categoría «Otro (indicar)». Es el único cambio al servicio: `reason.required` acepta también una señal. Es compatible con todo lo existente.
- **Se amplía la comprobación de #41:** la lista de pantallas cubiertas suma las de este change y la regla de señales de resultado suma `successMessage` y `outcome`. `publish-offer` y `job-profile` tienen `<textarea` legítimos (la descripción de la oferta, la presentación del perfil): se declaran como excepciones con su razón.
- **Se elimina lo anterior:** `confirmingCloseId`, `closeError`, el formulario inline de `app-report-action` (`open`, `formError`, `categoryError`, `explanationError`, `outcome`), `successMessage` y `success` de las cinco pantallas y los estilos que solo ellos usaban.

### Qué se queda en la pantalla (no pasa al toast)

Lo que ya fija `openspec/config.yaml`: el error de carga de cada pantalla, los estados de carga, los errores de campo, el contenido persistente (el estado de la solicitud de verificación, el marcador «Reportado») y los mensajes que explican o instruyen: el aviso de sesión vencida del inicio de sesión, las indicaciones de la recuperación de contraseña y el aviso de reenvío del código de `/register`.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: el formulario de reporte y su resultado en la interfaz.
- `job-offers`: el cierre de una oferta propia, la ubicación del resultado en el formulario de publicación y el enlace «Ver mis ofertas».
- `job-applications`: el cambio de estado de una postulación recibida (requisito nuevo en la interfaz).
- `job-seeker-profiles`: el resultado de guardar el perfil laboral.
- `user-auth`: el guardado de la cuenta, el envío de la solicitud de verificación y el registro (requisitos nuevos en la interfaz).
- `action-feedback`: el motivo con obligatoriedad dinámica y la lista de pantallas que cubre la comprobación.

## Impact

- **Solo frontend; ningún endpoint cambia.** Sin impacto en `docs/api.md`, `scripts/e2e-api.ps1` ni la configuración de producción.
- Frontend: `my-offers`, `employer-applications`, `app-report-action`, `account`, `company-verification`, `register`, `publish-offer`, `job-seeker-profile` y sus specs; el servicio y el componente del diálogo (un cambio pequeño) y `check-action-feedback.mjs`. `app-report-action` se usa en tres pantallas más (detalle de la oferta, «Mis postulaciones», postulaciones recibidas): sus pruebas se ajustan.
- Documentación: punto 14 de `docs/frontend_conventions.md` (la lista de pantallas cubiertas y retirar lo que describa el patrón anterior), `docs/orden-de-implementacion.md` y el bloque «Acciones sobre un registro» de `openspec/config.yaml` (el patrón anterior deja de existir en alguna pantalla), y el catálogo de `/design-guide` si se agrega una variante.
- Relaciones: **depende de #41** ✅ archivado. Va antes de `add-list-pagination-and-filters` (#39) para «Mis ofertas» y las postulaciones recibidas, y se coordina con `localize-domain-labels` (#30), que cambia textos de estas pantallas.

### Estándares que aplican, definen o modifican

- **`docs/frontend_conventions.md` (puntos 11 a 14) y `openspec/config.yaml`:** aplica el patrón de #40 y #41; no define uno nuevo. Modifica el servicio del diálogo de forma compatible, documentada en el spec `action-feedback`.
- **Puntos 11, 12 y 13** dentro de cada diálogo y en los formularios que se tocan: `finalize()` en cada llamada, errores de campo bajo el campo y el general junto al botón de envío. Las pantallas que lo incumplan se corrigen aquí.
- **Accesibilidad:** los resultados se anuncian por `role="status"` o `role="alert"` y ninguna acción pierde el foco al cerrarse su diálogo.
- No modifica el contrato de la API.

## Fuera de alcance

- Las pantallas de moderación (#41) y construir el modal y el toast (#40).
- Agregar acciones nuevas o cambiar cuándo un dato es obligatorio.
- Un enlace o una acción dentro del toast (por eso «Ver mis ofertas» queda como enlace persistente).
- La recuperación de contraseña y el mensaje de éxito del inicio de sesión: son instrucciones que se quedan en la pantalla.
- Mostrar con toast los errores inesperados desde el interceptor.
- Reescribir los textos, salvo lo necesario para que lean bien como toast; los rótulos de dominio son de `localize-domain-labels` (#30).

## Decisiones tomadas

1. **El marcador «Reportado» persiste** y el éxito se informa también con un toast (opción A confirmada).
2. **Aceptar y rechazar una postulación se confirman en un diálogo;** «Marcar en revisión» es un toast. La transición `SUBMITTED` o `IN_REVIEW` a `ACCEPTED` o `REJECTED` no se puede deshacer (`JobApplication.updateStatus`), y la interfaz no ofrece ninguna acción después.
3. **El aviso de reenvío del código se queda en la pantalla** como instrucción que se puede releer.
4. **«Ver mis ofertas» queda como enlace persistente** porque el toast no lleva enlaces.
