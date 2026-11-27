# Proposal

> **Alcance a futuro.** Este change es solo `proposal.md`: fija la intención y deja decisiones pendientes con recomendación. No tiene specs, diseño ni tareas. Se desarrolla con `/opsx:propose add-action-dialogs` cuando llegue su turno. Es solo frontend: no cambia ningún endpoint.
>
> **Decisión tomada: modal + toast.** Las acciones sobre un registro se piden y confirman en un **modal** y su resultado se informa con un **toast**. Está registrada en `openspec/config.yaml` para todo change nuevo o relacionado. Este change construye ese patrón (los cimientos) y lo estrena en una pantalla; **migrar todo lo que ya existe es el change `unify-action-feedback` (#41)**. El nombre de este change se conserva aunque ahora incluye el toast.

## Why

Cuando una acción recae sobre una fila de un listado o sobre un registro concreto (advertir o suspender una cuenta, ocultar una oferta, revocar una verificación), la interfaz pide hoy el motivo de tres maneras distintas, y ninguna deja claro sobre qué se está actuando:

| Pantalla | Cómo pide el motivo hoy |
|---|---|
| `/admin/users` | **Un solo `textarea` compartido** arriba de la página para «Advertir», «Suspender» y «Restaurar» de cualquier cuenta |
| `/admin/reports` | Un `textarea` compartido arriba («Motivo de resolución») para resolver o descartar cualquier reporte |
| `/admin/offers` | Confirmación inline dentro de cada tarjeta, con su propio campo de motivo |
| `/admin/company-verifications` | Campo de motivo y confirmación inline dentro de cada tarjeta |
| `/my-offers` | Confirmación inline del cierre, sin motivo |
| Reportar una oferta o una cuenta | Formulario inline dentro de `app-report-action` |

Los problemas se acumulan donde el motivo es compartido: el campo está lejos del botón que lo usa, el motivo escrito para una cuenta puede aplicarse sin querer a otra, tras un fallo el texto queda ahí para la siguiente acción, y la pantalla no dice en ningún momento «vas a suspender a *esta* persona». En las tarjetas con confirmación inline el formulario empuja el resto del listado.

El **resultado** tampoco se informa de una sola manera: cada pantalla guarda su propio mensaje fijo («Cuenta actualizada.», «Tus cambios se guardaron.») que ocupa un lugar de la página, queda visible hasta la siguiente acción y no sobrevive a una navegación. Y no hay ninguna primitiva de diálogo ni de aviso en el proyecto: ni componente propio ni biblioteca.

## What Changes

- **Un diálogo modal reutilizable** para toda acción sobre un registro. Al elegir la acción se abre un modal que nombra la acción y el registro («Advertir a Ana Torres»), explica en una línea la consecuencia («La persona recibirá un aviso con este motivo»), pide el motivo en su propio `textarea` y ofrece «Cancelar» y el botón de la acción.
- **Un componente base y una variante con motivo.** El base resuelve lo difícil una sola vez: se abre y se cierra, atrapa el foco, se cierra con Escape, inutiliza el fondo, devuelve el foco al botón que lo abrió y se anuncia a los lectores de pantalla. La variante con motivo agrega el campo (obligatorio u opcional, con contador del máximo del servidor), el error del campo bajo el campo, el error de la operación junto a los botones, el estado «Enviando…» con el cierre bloqueado mientras dura la petición y el estilo destructivo para suspender, revocar, rechazar o cerrar. Tras un error el diálogo sigue abierto con el texto escrito; solo se cierra al tener éxito.
- **La misma variante sin campo** para las confirmaciones simples, como cerrar una oferta propia.
- **Espacio para campos propios del diálogo:** un cuerpo que cada acción completa, por ejemplo la duración de una suspensión, la categoría de un reporte o la acción al resolver un reporte.
- **Un toast para informar el resultado.** Un servicio único (`ToastService`) y un contenedor montado en la raíz de la aplicación, **fuera del layout**, para que lo usen también las pantallas administrativas (que tienen su propia cabecera) y para que un aviso sobreviva a una navegación. Es de dos clases: el **éxito**, que se anuncia con `role="status"` y desaparece solo, y el **fallo de una acción que no tiene modal**, que se anuncia con `role="alert"` y se queda hasta que la persona lo cierra. No roba el foco, se puede cerrar y respeta la preferencia de movimiento reducido.
- **El primer uso real: `/admin/users`.** «Advertir», «Suspender» y «Restaurar» pasan al modal y su resultado al toast, y desaparecen el `textarea` compartido y el mensaje fijo de esa página. Es la pantalla donde el problema es más claro y donde `add-user-warnings` (#15) acaba de agregar una acción; sirve de referencia para el resto.
- **El patrón queda documentado como estándar** en `docs/frontend_conventions.md`: cuándo usar un modal, qué contiene, cómo se comportan sus errores y qué se informa con un toast y qué se queda en la pantalla.

Lo que ya existe en las demás pantallas **no se toca aquí**: lo migra `unify-action-feedback` (#41).

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: las acciones sobre cuentas de la pantalla de cuentas piden el motivo en un diálogo y su resultado se informa con un toast.

## Impact

- **Solo frontend; ningún endpoint cambia.** No hay impacto en `docs/api.md`, en `scripts/e2e-api.ps1` ni en la configuración de producción.
- Frontend: los componentes nuevos en `shared/ui` (diálogo base, diálogo con motivo y contenedor de toasts), el servicio en `core`, el montaje del contenedor en el componente raíz, la pantalla `admin-users` con su spec y los specs de los componentes nuevos (incluido el foco, Escape y el cierre bloqueado mientras se envía).
- Documentación: `docs/frontend_conventions.md` (el patrón nuevo, ver «Estándares»).
- Relaciones: **es el cimiento de `unify-action-feedback` (#41)**, que depende de él. Conviene **antes** de `add-temporary-suspension-ui` (#16), que necesita elegir una duración y un motivo en el mismo paso, y de `add-admin-appeals-ui` (#26) y `add-company-verification-documents` (#38), que traen acciones nuevas sobre registros. Reemplaza el `textarea` compartido que hoy usa `add-user-warnings` (#15) para «Advertir»; no lo bloquea. Se coordina con `add-ui-transitions` (#31), que decide cómo se animan la entrada y la salida de un diálogo y de un toast.

### Estándares que aplican, definen o modifican

- **`docs/frontend_conventions.md` — patrón nuevo que este change define:** el diálogo de acción (contrato de abrir, cerrar, foco, Escape y estados), el toast de resultado y la regla de qué va en cada uno. Se documenta como estándar y se aplica a la pantalla del alcance; las demás las alcanza #41.
- **`openspec/config.yaml`:** ya registra la decisión (contexto, reglas por artefacto y guía de `apply`). Este change la mantiene al día si el diseño ajusta algo.
- **Puntos 11, 12 y 13 de esas convenciones**, ahora dentro del diálogo: estado de carga con texto contextual, `finalize()` en cada llamada y los errores del campo bajo el campo y el general junto al botón de envío.
- **Accesibilidad:** el diálogo es un modal real (`aria-modal`, nombre y descripción accesibles, foco atrapado y devuelto, Escape, objetivo táctil suficiente) y el toast se anuncia sin mover el foco; hoy ningún componente del proyecto lo garantiza.
- No modifica el contrato de la API.

## Fuera de alcance

- **Migrar las demás pantallas y todos los mensajes de resultado existentes:** es `unify-action-feedback` (#41).
- **Mostrar con toast los errores inesperados de cualquier petición** (red caída, 500) de forma global desde el interceptor: cada pantalla sigue decidiendo cómo muestra un fallo de carga.
- **Paneles laterales, menús contextuales o ventanas que no sean una acción sobre un registro** (inicio de sesión, formularios de página completa como publicar una oferta).
- **Deshacer una acción** tras confirmarla, y **acciones dentro del toast** (por ejemplo «Deshacer»).
- **Cambiar los motivos obligatorios u opcionales de cada acción:** este change cambia dónde y cómo se pide, no cuándo es obligatorio; eso lo fijan los specs de cada acción.

## Decisiones pendientes

Ninguna está resuelta con quien decide el producto, salvo la de usar modal y toast; cada una lleva la recomendación con la que se partiría.

1. **Con qué se construye el modal.** Opciones: el elemento nativo `<dialog>` con `showModal()`, el `Dialog` de Angular CDK (una dependencia nueva) o un componente propio con atrapado de foco a mano. Recomendación: **`<dialog>` nativo con un componente envoltorio**. Ya da foco atrapado, Escape, fondo inerte y capa superior sin dependencias, y las pruebas del proyecto corren en un Chrome real, donde funciona. El CDK solo se justificaría si hiciera falta apilar diálogos o posicionarlos de forma compleja.
2. **Cuándo no usar un modal.** Recomendación: toda acción que cambie el estado de un registro y pida o confirme algo usa el modal; una acción reversible y sin consecuencias (marcar un aviso como leído) sigue siendo un clic directo con, si hace falta, un toast.
3. **El motivo, tras un fallo o al cerrar.** Recomendación: tras un error el modal sigue abierto con el texto para reintentar; al cancelar o al confirmar con éxito, el motivo se descarta.
4. **Cerrar mientras se envía.** Recomendación: Escape, el fondo y «Cancelar» quedan bloqueados mientras la petición está en curso, para que no se pierda el resultado.
5. **Cómo se comporta el toast.** Recomendación: abajo a la derecha (ancho completo en pantallas estrechas), hasta tres a la vez, el éxito se cierra solo a los 5 segundos y se pausa al pasar el cursor o al recibir el foco, el fallo no se cierra solo y todos tienen botón de cierre.
6. **Cómo se ve el modal en pantallas estrechas.** Recomendación: un diálogo centrado de ancho máximo moderado que ocupa todo el ancho por debajo de unos 600 px, con los botones apilados.
7. **Dónde se monta el contenedor del toast.** Recomendación: en el componente raíz de la aplicación, junto al `router-outlet`, y no en el layout, porque las pantallas administrativas y de autenticación están fuera de él.
