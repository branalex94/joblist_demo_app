# Proposal

> **Alcance a futuro.** Este change es solo `proposal.md`: fija la intención y deja decisiones pendientes con recomendación. No tiene specs, diseño ni tareas. Se desarrolla con `/opsx:propose unify-personal-action-feedback` cuando llegue su turno. Es solo frontend: no cambia ningún endpoint.
>
> **Segunda parte de `unify-action-feedback` (#41)**, que migra la moderación y crea la comprobación contra el regreso al patrón anterior. **Depende de él**: este change amplía esa comprobación a las pantallas que migra. Ambos dependen de `add-action-dialogs` (#40), ya archivado.

## Why

Después de #41 el patrón anterior (un formulario inline para pedir el dato, una confirmación dentro de la tarjeta y un mensaje fijo de resultado) sobrevive solo en las pantallas personales. Cada pantalla nueva que las toque tendría que decidir entre dos formas de hacer lo mismo, y `openspec/config.yaml` obliga a migrar una pantalla cuando un change la toca.

## What Changes

- **Las acciones que hoy piden el dato de otra manera pasan al modal:**

| Pantalla | Acciones | Hoy | Después |
|---|---|---|---|
| `/my-offers` | Cerrar una oferta | Confirmación inline sin motivo (`confirmingCloseId`) | Modal de confirmación |
| Reportar una oferta o una cuenta (`app-report-action`) | Reportar | Formulario inline | Modal con la categoría y la explicación (campos propios) |
| Postulaciones recibidas | Aceptar o rechazar una postulación | Cambio directo con un mensaje fijo | Modal de confirmación solo para rechazar (ver decisión 1); un toast para aceptar |

- **Los mensajes fijos de resultado pasan al toast:**

| Pantalla | Mensaje de resultado hoy |
|---|---|
| `/account` | «Tus cambios se guardaron.» |
| `/company-verification` | «La solicitud quedó pendiente de revisión.» |
| `/publish-offer` | «La oferta quedó en estado …» |
| `/job-profile` | Mensaje de éxito al guardar el perfil laboral |
| Registro (`/register`) | «Teléfono verificado. Ya puedes iniciar sesión.» y «Si puedes recibir otro código…» |
| Reportar (`app-report-action`) | Confirmación del envío |
| Postulaciones recibidas, cierre de oferta propia | Resultado de cambiar un estado o cerrar |

  El de registro ya navega a otra pantalla justo después: con el toast montado en la raíz, el aviso **sobrevive a la navegación**, que el mensaje fijo no lograba.

- **Se elimina lo anterior:** los estados de «confirmando» por tarjeta, las señales `message` y `success` de resultado, el formulario inline de reportar y los estilos que solo ellos usaban. Las pruebas pasan a ejercitar el modal y el toast.
- **Se amplía la comprobación** que crea #41 a estas pantallas, para que el patrón anterior no vuelva a ninguna.

### Qué se queda en la pantalla (no pasa al toast)

Lo que ya fija `openspec/config.yaml`: el error de carga de un listado, los estados de carga, los errores de campo, el contenido persistente (por ejemplo «Ya te postulaste · Estado: Aceptada», el estado de una solicitud) y **los mensajes que explican por qué la persona está en esa pantalla o que traen instrucciones que debe poder releer**: el aviso de sesión vencida del inicio de sesión y las indicaciones de la recuperación de contraseña y de la verificación del teléfono.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: el reporte desde las pantallas públicas.
- `user-auth`: el guardado de la cuenta, el envío de la solicitud de verificación y el registro.
- `job-offers`: el cierre de una oferta propia y el resultado de publicar.
- `job-applications`: el resultado de cambiar el estado de una postulación recibida.
- `job-seeker-profiles`: el resultado de guardar el perfil laboral.
- `action-feedback`: la lista de pantallas que cubre la comprobación.

## Impact

- **Solo frontend; ningún endpoint cambia.**
- Frontend: las pantallas de las tablas, `app-report-action` y sus specs.
- Documentación: `docs/frontend_conventions.md` (retirar lo que describa el patrón anterior).
- Relaciones: **depende de `unify-action-feedback` (#41)**. Se coordina con `localize-domain-labels` (#30), que cambia los textos de varias pantallas, y con `add-list-pagination-and-filters` (#39) en «Mis ofertas» y las postulaciones recibidas.
- **API del diálogo:** `ActionDialogService.open(config)` con `reason`, `body`, `canConfirm`, `returnFocus`, `run` y `successMessage`; `ToastService` aporta `success` y `error`.

### Estándares que aplican, definen o modifican

- **`docs/frontend_conventions.md` y `openspec/config.yaml`:** aplica el patrón de #40; no define uno nuevo. Al archivarse, `config.yaml` deja de decir que el patrón anterior sigue vigente en alguna pantalla.
- **Puntos 11, 12 y 13 de las convenciones** dentro de cada diálogo.
- **Accesibilidad:** los resultados se anuncian por `role="status"` o `role="alert"` y ninguna acción pierde el foco al cerrarse su diálogo.
- No modifica el contrato de la API.

## Fuera de alcance

- Las pantallas de moderación (#41) y la construcción del modal y el toast (#40).
- Agregar acciones nuevas o cambiar cuándo un dato es obligatorio.
- Mostrar con toast los errores inesperados desde el interceptor.
- Reescribir los textos, salvo lo necesario para que lean bien como toast; los rótulos de dominio son de `localize-domain-labels` (#30).

## Decisiones pendientes

1. **Qué hacer con las acciones que cambian un estado sin motivo.** Aceptar o rechazar una postulación no pide motivo hoy. Recomendación: un modal de confirmación solo donde la acción no tiene vuelta atrás (rechazar) y un toast en las demás.
2. **Qué conserva su mensaje en la pantalla.** Recomendación: la lista de la sección «Qué se queda en la pantalla».
3. **Orden frente a `add-list-pagination-and-filters` (#39).** Recomendación: este change antes que la paginación de «Mis ofertas» y de las postulaciones, por la misma razón que en #41.
