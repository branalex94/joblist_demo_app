# Proposal

> **Decisiones tomadas.** Las acciones sobre un registro se piden y confirman en un **modal** y su resultado se informa con un **toast** (registrado en `openspec/config.yaml` para todo change nuevo o relacionado). El modal se abre con un **servicio con configuración** (el diálogo es dueño del envío, del error y del toast) y se construye con el **`<dialog>` nativo**, sin dependencias nuevas. Este change construye ese patrón (los cimientos) y lo estrena en una pantalla; **migrar todo lo que ya existe es `unify-action-feedback` (#41)**. El nombre se conserva aunque ahora incluye el toast. Es solo frontend: no cambia ningún endpoint.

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

Además, la parte difícil (bloquear el cierre mientras se envía, apagar el indicador con `finalize()`, mostrar el error sin perder el texto, devolver el foco) hoy está repetida, con variaciones, en cada pantalla. Un diálogo que la resuelva una sola vez hace que cada flujo nuevo sea una configuración y no otra copia.

## What Changes

- **Un servicio para abrir diálogos de acción** (`ActionDialogService`). Una pantalla lo llama con una configuración (el título con la acción y el registro, la consecuencia en una línea, el motivo, los campos propios y qué hacer al confirmar) y recibe el resultado cuando la acción tiene éxito. El diálogo es un `<dialog>` nativo con `showModal()`, creado por el servicio, y se cierra solo.
- **El diálogo es dueño de lo difícil:** pide el motivo en su propio `textarea` (obligatorio u opcional, con contador del máximo del servidor), muestra el error del campo bajo el campo y el error de la operación junto a los botones, apaga el indicador con `finalize()`, bloquea el cierre mientras la petición está en curso, conserva el texto tras un error, devuelve el foco al terminar y, al tener éxito, se cierra y muestra el toast.
- **Campos propios del diálogo** mediante un `TemplateRef` que declara la pantalla, de modo que se enlaza a las señales de la propia pantalla (por ejemplo, la acción y la fecha de fin al resolver un reporte, o la categoría al reportar). Una confirmación sin motivo (cerrar una oferta propia) es la misma configuración sin el campo.
- **Un toast para informar el resultado.** Un servicio (`ToastService`) y un contenedor montado en la raíz de la aplicación, **fuera del layout**, para que lo usen también las pantallas administrativas y para que un aviso sobreviva a una navegación. Es de dos clases: el **éxito**, anunciado con `role="status"`, que desaparece solo, y el **fallo de una acción sin modal**, anunciado con `role="alert"`, que se queda hasta que la persona lo cierra. El contenedor existe siempre (vacío hasta que haya algo que anunciar) para que los lectores de pantalla lo lean; no roba el foco, se puede cerrar y respeta el movimiento reducido.
- **El primer uso real: `/admin/users`.** «Advertir», «Suspender» y «Restaurar» pasan al diálogo y su resultado al toast; desaparecen el `textarea` compartido, el mensaje fijo y el estado de «acción en curso» de esa página. Es la pantalla donde el problema es más claro y donde `add-user-warnings` (#15) acaba de agregar una acción; sirve de referencia para el resto.
- **El foco no se pierde.** Si la fila sobre la que se actuó cambia sus botones o desaparece (suspender convierte «Advertir» y «Suspender» en «Restaurar»; aprobar una verificación la quita de la lista), el diálogo devuelve el foco a un destino que la pantalla indica, y si no lo indica, al encabezado de la pantalla.
- **Documentación del patrón:** un punto nuevo en `docs/frontend_conventions.md` (cuándo usar el diálogo, qué contiene, cómo se comportan sus errores y qué se informa con un toast) y demostraciones de ambos componentes en la guía de diseño (`design-guide`, solo en desarrollo).

Lo que ya existe en las demás pantallas **no se toca aquí**: lo migra `unify-action-feedback` (#41).

## Capabilities

### New Capabilities

- `action-feedback`: cómo se piden y confirman las acciones sobre un registro (el diálogo) y cómo se informa su resultado (el toast), con sus reglas de foco, accesibilidad y errores. Es el spec que gobierna el patrón y que #41 aplicará al resto de las pantallas.

### Modified Capabilities

- `moderation`: la pantalla de cuentas pide el motivo de advertir, suspender y restaurar en el diálogo e informa el resultado con el toast.

## Impact

- **Solo frontend; ningún endpoint cambia.** No hay impacto en `docs/api.md`, en `scripts/e2e-api.ps1`, ni en la configuración de producción.
- Frontend: los servicios en `core/feedback` (`ActionDialogService` y `ToastService`), los componentes en `shared/ui` (el diálogo y el contenedor de toasts), el montaje del contenedor en el componente raíz, la pantalla `admin-users`, la guía de diseño y los specs de cada pieza (incluidos foco, Escape, cierre bloqueado y temporizadores simulados).
- Documentación: `docs/frontend_conventions.md` (el patrón nuevo) y la guía de diseño.
- Relaciones: **es el cimiento de `unify-action-feedback` (#41)**, que depende de él. Conviene **antes** de `add-temporary-suspension-ui` (#16), que necesita elegir una duración y un motivo en el mismo paso (un campo propio del diálogo), y de `add-admin-appeals-ui` (#26) y `add-company-verification-documents` (#38), que traen acciones nuevas sobre registros. Reemplaza el `textarea` compartido que hoy usa `add-user-warnings` (#15). Se coordina con `add-ui-transitions` (#31), que decide cómo se animan la entrada y la salida de un diálogo y de un toast.

### Estándares que aplican, definen o modifican

- **`docs/frontend_conventions.md` y `action-feedback` — patrón nuevo que este change define:** el diálogo de acción (abrir, cerrar, foco, Escape, estados), el toast de resultado y la regla de qué va en cada uno. Se documenta como estándar y se escribe como requisitos verificables en el spec `action-feedback`; se aplica a la pantalla del alcance y las demás las alcanza #41.
- **`openspec/config.yaml`:** ya registra la decisión (contexto, reglas por artefacto y guía de `apply`). Este change mantiene su texto al día si el diseño ajusta algo.
- **Puntos 11, 12 y 13 de las convenciones**, ahora dentro del diálogo: estado de carga con texto contextual, `finalize()` en cada llamada y los errores del campo bajo el campo y el general junto al botón de envío.
- **Accesibilidad:** el diálogo es un modal real (nombre y descripción accesibles, foco atrapado y devuelto, Escape, fondo inerte, objetivo táctil suficiente) y el toast se anuncia sin mover el foco; hoy ningún componente del proyecto lo garantiza.
- No modifica el contrato de la API.

## Fuera de alcance

- **Migrar las demás pantallas y todos los mensajes de resultado existentes:** es `unify-action-feedback` (#41).
- **Mostrar con toast los errores inesperados de cualquier petición** (red caída, 500) de forma global desde el interceptor: cada pantalla sigue decidiendo cómo muestra un fallo de carga.
- **Apilar un diálogo sobre otro, paneles laterales, menús contextuales** o ventanas que no sean una acción sobre un registro (inicio de sesión, formularios de página completa como publicar una oferta).
- **Deshacer una acción** tras confirmarla, y **acciones dentro del toast** (por ejemplo «Deshacer»).
- **Animaciones de entrada y salida:** son de `add-ui-transitions` (#31); aquí el diálogo y el toast aparecen sin animar.
- **Cambiar los motivos obligatorios u opcionales de cada acción:** este change cambia dónde y cómo se pide, no cuándo es obligatorio; eso lo fijan los specs de cada acción.

## Decisiones tomadas y valores por defecto

Lo resuelto con quien decide el producto: modal más toast, servicio con configuración y `<dialog>` nativo. El resto parte de estos valores por defecto, que se pueden cambiar en el diseño sin tocar lo anterior:

1. **El fondo no cierra el diálogo** (en un `<dialog>` nativo el clic fuera llega al propio elemento y cerraría perdiendo un motivo ya escrito). Escape y «Cancelar» cierran, salvo mientras se envía.
2. **El toast:** abajo a la derecha (ancho completo en pantallas estrechas), hasta tres a la vez, el éxito se cierra solo a los 5 segundos y se pausa al pasar el cursor o recibir el foco, el fallo no se cierra solo y todos tienen botón de cierre.
3. **Pantallas estrechas:** el diálogo ocupa todo el ancho por debajo de unos 600 px, con los botones apilados.
4. **Cuándo no usar un diálogo:** una acción reversible y sin consecuencias (marcar un aviso como leído) sigue siendo un clic directo, con un toast si hace falta informarla.
5. **Cierre y motivo:** tras un error el diálogo sigue abierto con el texto escrito; al cancelar o al tener éxito el motivo se descarta.
