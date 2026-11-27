# Proposal

> **Alcance a futuro.** Este change es solo `proposal.md`: fija la intención y deja decisiones pendientes con recomendación. No tiene specs, diseño ni tareas. Se desarrolla con `/opsx:propose unify-action-feedback` cuando llegue su turno. Es solo frontend: no cambia ningún endpoint.
>
> **Depende de `add-action-dialogs` (#40)**, que construye el modal y el toast y los estrena en `/admin/users`. Este change aplica ese patrón a **todo lo que ya existe**. La decisión (modal para pedir y confirmar, toast para informar el resultado) está registrada en `openspec/config.yaml`.

## Why

Mientras el patrón decidido no se aplique a lo que ya existe, el proyecto convive con dos formas de hacer lo mismo y cada pantalla nueva tiene que elegir una. Hoy hay **tres maneras de pedir un motivo** (un `textarea` compartido en la página, una confirmación inline dentro de cada tarjeta y un formulario inline) y **una docena de mensajes fijos de resultado** repartidos por las pantallas (doce localizados en el código; los de cerrar una oferta y cambiar el estado de una postulación recibida están en la lista pero hay que confirmarlos), cada uno con su propia señal, su propio estilo y su propia vida útil. Dos efectos concretos:

- **La persona no sabe sobre qué actúa ni si funcionó:** un motivo escrito arriba puede aplicarse a otra fila, y el resultado es un texto que ocupa un lugar de la página y se queda hasta la siguiente acción.
- **Cada change que agrega una acción vuelve a decidir cómo se hace**, y como la decisión ya está tomada, lo coherente es que lo existente y lo nuevo hablen igual.

## What Changes

- **Las acciones sobre un registro que hoy piden el motivo de otra manera pasan al modal:**

| Pantalla | Acciones | Hoy | Después |
|---|---|---|---|
| `/admin/reports` | Resolver y descartar un reporte (con acción sobre el objetivo) | `textarea` compartido arriba («Motivo de resolución») | Modal con motivo y la acción que se aplica |
| `/admin/offers` | Aprobar, rechazar, ocultar, restaurar, cerrar | Confirmación inline con campo propio en cada tarjeta | Modal con motivo |
| `/admin/company-verifications` | Aprobar, rechazar, revocar | Motivo inline en cada tarjeta y confirmación inline de la revocación | Modal con motivo (opcional al aprobar, obligatorio al rechazar y al revocar) |
| `/my-offers` | Cerrar una oferta | Confirmación inline sin motivo | Modal de confirmación |
| Reportar una oferta o una cuenta (`app-report-action`) | Reportar | Formulario inline | Modal con la categoría y la explicación |

  `/admin/users` ya está migrada por `add-action-dialogs` (#40).

- **Los mensajes fijos de resultado pasan al toast:**

| Pantalla | Mensaje de resultado hoy |
|---|---|
| Moderación: cuentas, reportes, ofertas, verificaciones y categorías | Una señal `message` por pantalla («Cuenta actualizada.» y similares) |
| `/account` | «Tus cambios se guardaron.» |
| `/company-verification` | «La solicitud quedó pendiente de revisión.» |
| `/publish-offer` | «La oferta quedó en estado …» |
| `/job-profile` | Mensaje de éxito al guardar el perfil laboral |
| Registro (`/register`) | «Teléfono verificado. Ya puedes iniciar sesión.» y «Si puedes recibir otro código…» |
| Reportar (`app-report-action`) | Confirmación del envío |
| Postulaciones recibidas, cierre de oferta propia | Resultado de cambiar un estado o cerrar |

  El de registro ya hoy navega a otra pantalla justo después: con el toast montado en la raíz, el aviso **sobrevive a la navegación**, que el mensaje fijo no lograba.

- **Se elimina lo anterior:** los `textarea` compartidos, los estados de «confirmando» por tarjeta (`confirmingId`, `confirmingCloseId` y similares), las señales `message` y `success` de resultado, y los estilos que solo ellos usaban. Las pruebas de cada flujo pasan a ejercitar el modal y el toast.
- **Se protege contra el regreso al patrón anterior** (ver decisión pendiente 3): una comprobación automática que haga fallar el build si una pantalla vuelve a pedir un motivo fuera de un diálogo.

### Qué se queda en la pantalla (no pasa al toast)

Lo que ya fija `openspec/config.yaml`: el error de carga de un listado (`app-error-state`), los estados de carga, los errores de campo, el contenido persistente (por ejemplo «Ya te postulaste · Estado: Aceptada», el estado de una solicitud) y **los mensajes que explican por qué la persona está en esa pantalla o que traen instrucciones que debe poder releer**: el aviso de sesión vencida del inicio de sesión y las indicaciones de la recuperación de contraseña y de la verificación del teléfono.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: las acciones y los resultados de las pantallas de reportes y categorías, y el reporte desde las pantallas públicas.
- `user-auth`: la aprobación, el rechazo y la revocación de una verificación de empresa, el guardado de la cuenta, el envío de la solicitud de verificación y el registro.
- `job-offers`: las acciones de moderación sobre ofertas, el cierre de una oferta propia y el resultado de publicar.
- `job-applications`: el resultado de cambiar el estado de una postulación recibida.
- `job-seeker-profiles`: el resultado de guardar el perfil laboral.

## Impact

- **Solo frontend; ningún endpoint cambia.** No hay impacto en `docs/api.md`, en `scripts/e2e-api.ps1` ni en la configuración de producción.
- Frontend: las pantallas de la tabla, `app-report-action` y sus specs. La parte más pesada son las pruebas: cada flujo hoy se prueba contra un campo inline y un mensaje de la página, y pasa a probarse a través del diálogo y del servicio de toast.
- Documentación: `docs/frontend_conventions.md` (el patrón ya lo documenta #40; aquí se actualizan los ejemplos y se retira lo que describa el patrón anterior).
- Relaciones: **depende de `add-action-dialogs` (#40)**. Toca las mismas pantallas que `add-list-pagination-and-filters` (#39), que migra los mismos listados a páginas con filtros: **no los hagas en paralelo**; se coordina cuál va primero para no resolver los mismos archivos dos veces. Conviene antes de `add-temporary-suspension-ui` (#16), `add-admin-appeals-ui` (#26) y `add-company-verification-documents` (#38), que traen acciones nuevas y deberían nacer ya con el patrón. Se coordina con `localize-domain-labels` (#30), que cambia los textos de varias de estas pantallas.
- **La API final de #40 (archivado):** `ActionDialogService.open(config)` con `reason` (obligatorio u opcional), `body` (un `TemplateRef` que se enlaza con `let-busy="busy"`), `canConfirm` (una señal), `returnFocus`, `run` y `successMessage`; devuelve un `Observable` que emite el resultado una vez y completa sin emitir al cancelar. `ToastService` aporta `success` y `error`. `/admin/users` es la pantalla de referencia y `/design-guide` el catálogo de variantes.

### Estándares que aplican, definen o modifican

- **`docs/frontend_conventions.md` y `openspec/config.yaml`:** este change aplica el patrón que #40 define y que la configuración ya registra; no define uno nuevo.
- **Puntos 11, 12 y 13 de las convenciones** dentro de cada diálogo: estado de carga con texto contextual, `finalize()` en cada llamada y errores del campo bajo el campo y el general junto al botón de envío. Las pantallas que se toquen y los incumplan se corrigen en el mismo change.
- **Accesibilidad:** los resultados se anuncian por `role="status"` o `role="alert"` del toast y ninguna acción pierde el foco al cerrarse su diálogo.
- No modifica el contrato de la API.

## Fuera de alcance

- **Construir el modal y el toast:** es `add-action-dialogs` (#40).
- **Agregar acciones nuevas o cambiar cuándo un motivo es obligatorio:** cada acción conserva su regla; cambia dónde y cómo se pide y se informa.
- **Mostrar con toast los errores inesperados de cualquier petición de forma global** (desde el interceptor): cada pantalla sigue decidiendo cómo muestra un fallo de carga.
- **Reescribir los textos de los mensajes**, salvo lo necesario para que lean bien como toast (corto, sin repetir el nombre de la pantalla). Los rótulos de dominio son de `localize-domain-labels` (#30).
- **Deshacer una acción.**

## Decisiones pendientes

Ninguna está resuelta con quien decide el producto, salvo la de usar modal y toast; cada una lleva la recomendación con la que se partiría.

1. **Cómo se parte.** Es muchas pantallas. Recomendación: dos changes: (a) la moderación (reportes, ofertas, verificaciones, categorías), donde está el motivo y donde se concentra el dolor; (b) lo personal (cierre de «Mis ofertas», guardados de cuenta, perfil, publicar, solicitud de verificación, registro, reportar y postulaciones recibidas).
2. **Qué hacer con las acciones que cambian un estado sin motivo.** Aceptar o rechazar una postulación recibida y desactivar una categoría no piden motivo hoy. Recomendación: un modal de confirmación solo donde la acción no tiene vuelta atrás (rechazar una postulación, desactivar una categoría) y un toast en las demás; **renombrar una categoría** sigue siendo edición en su sitio, que no es una acción de motivo.
3. **Cómo se evita el regreso al patrón anterior.** Recomendación: una prueba que recorra las plantillas y falle si encuentra un `<textarea` de motivo fuera de un diálogo o una señal `message` de resultado en una pantalla de acciones, con la misma idea que `EnvelopeCoverageTest`: que el estándar no dependa de la disciplina de cada autor. La alternativa es una regla de revisión sin prueba, más barata pero que se olvida.
4. **Qué conserva su mensaje en la pantalla.** Recomendación: la lista de la sección «Qué se queda en la pantalla», que sigue el criterio de `config.yaml`: si el mensaje tiene que poder releerse o explica dónde está la persona, no es un toast.
5. **Orden frente a `add-list-pagination-and-filters` (#39).** Recomendación: primero este change en la moderación y después la paginación, porque cambiar las acciones simplifica las tarjetas que luego se paginan; si el #39 va primero, las tarjetas se migran dos veces.
