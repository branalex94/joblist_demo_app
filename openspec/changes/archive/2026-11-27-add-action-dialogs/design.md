## Context

Motivación y alcance en `proposal.md`; los requisitos, en `specs/action-feedback` y `specs/moderation`. Estado actual verificado en el código:

- El frontend es **Angular 18.2** con componentes standalone y señales. Las pantallas de moderación y `app-report-action` usan señales y `[value]`/`(input)`, no formularios reactivos (solo `company-verification` los usa). Los componentes de `shared/ui` son `app-button` (con la variante `danger`), `app-card`, `app-badge`, `app-loading-state` y `app-error-state`, y los estilos salen de los tokens de `styles/globals.scss` (`--color-primary`, `--color-danger`, `--radius-md`).
- El componente raíz es `AppComponent` con la plantilla `<router-outlet />` y nada más. Las pantallas administrativas y de autenticación viven **fuera** de `AppShellComponent`, que es quien pinta la cabecera global.
- No hay ninguna primitiva de diálogo ni de aviso. El foco se maneja a mano en un par de lugares (`document.getElementById(...)`), y solo `app-loading-state` respeta `prefers-reduced-motion`.
- `ApiFailure` normaliza los errores del servidor (`message`, `code`, `details`); la convención de los puntos 11, 12 y 13 de `docs/frontend_conventions.md` exige estado de carga con texto, `finalize()` y errores junto al campo y junto al botón de envío.
- La pantalla de cuentas (`admin-users`) tiene tres acciones (advertir, suspender, restaurar) que comparten un `textarea`, un mensaje fijo y un estado de «acción en curso». Al suspender o restaurar, la fila **cambia sus botones** (`@if (account.status === 'SUSPENDED')`).
- Las pruebas corren en Karma con un Chrome real, que soporta `<dialog>` y `showModal()`.

## Goals / Non-Goals

**Goals:** una sola implementación de lo difícil (envío, error, cierre bloqueado, foco, toast), expresable como una configuración, que cubra los siete casos de uso conocidos (cuentas, verificaciones, ofertas, reportes con campos propios, reportar con categoría, cerrar sin motivo y la suspensión temporal futura de #16), estrenada en `/admin/users`.

**Non-Goals:** migrar las demás pantallas (#41), animar la entrada y la salida (#31), apilar diálogos, un toast con acciones y los errores globales desde el interceptor.

## Decisions

### 1. Un servicio con configuración abre el diálogo

`ActionDialogService.open<T>(config)` devuelve un `Observable<T>` que **emite el resultado una vez, si la acción tiene éxito, y completa**; si la persona cancela, completa sin emitir. La pantalla solo reacciona al éxito:

```
interface ActionDialogConfig<T> {
  title: string;                        // «Advertir a Ana Torres»: la acción y el registro
  description?: string;                 // la consecuencia, en una línea
  confirmLabel: string;                 // «Advertir»
  tone?: 'default' | 'danger';          // estilo del botón de la acción
  reason?: { label: string; required: boolean; maxLength: number; missingMessage: string };  // sin él, es una confirmación
  body?: TemplateRef<ActionDialogBodyContext>;   // campos propios, declarados por la pantalla
  canConfirm?: Signal<boolean>;         // validez de los campos propios
  run: (input: { reason: string }) => Observable<T>;
  successMessage: (result: T) => string;         // el texto del toast
  returnFocus?: () => HTMLElement | null;        // destino si el control que abrió ya no existe
}
```

Es el diálogo y no la pantalla quien llama a `run`, apaga su estado con `finalize()`, muestra el error, bloquea el cierre y dispara el toast. Los campos propios llegan como un `TemplateRef` que declara la pantalla, de modo que se enlazan a **sus propias señales** (la acción y la fecha de fin al resolver un reporte, la categoría al reportar) sin obligarla a usar formularios reactivos; el contexto de la plantilla expone si hay un envío en curso para deshabilitarlos.

*Alternativas descartadas:*
- **Un componente declarativo por pantalla** (`<app-action-dialog [open] [busy] [error] (confirm)>`): cada pantalla repetiría el estado de abierto, de envío y de error, el `finalize()` y el toast, que es justo lo que hoy está repetido con variaciones en cinco pantallas.
- **Pedir un `FormGroup`:** ajeno al estilo de las pantallas de moderación y exige migrar sus campos.

### 2. El diálogo es el `<dialog>` nativo, creado por el servicio

El servicio crea `ActionDialogComponent` con `createComponent` en el inyector de entorno, lo conecta a la aplicación (`ApplicationRef.attachView`), lo agrega al `body`, le entrega la configuración y llama a `showModal()`. Al terminar lo desconecta y lo destruye. El navegador aporta el foco atrapado, el fondo inerte, la capa superior y Escape, sin código ni dependencias del proyecto. **El clic fuera no cierra el diálogo**: un `<dialog>` modal nativo no lo hace por sí mismo y no se le agrega un manejador, de modo que un motivo escrito no se pierde.

Los archivos van separados por convención: `shared/ui/action-dialog/action-dialog.component.{ts,html,css}` para el componente y `core/feedback/action-dialog.service.ts` para el servicio.

*Alternativa descartada:* el `Dialog` de `@angular/cdk`, que agregaría una dependencia para apilar y posicionar diálogos, algo que ningún caso pide.

### 3. Estados y bloqueo del cierre

```
 closed --open()--> idle --confirmar--> sending --exito--> closed (+ toast + resultado)
                      ^                    |
                      +------ error ------+    abierto, error junto a los botones, texto conservado
 Escape / «Cancelar»: permitidos en idle, bloqueados en sending
```

Mientras se envía, el evento `cancel` (Escape) se cancela y «Cancelar» y el botón de la acción se deshabilitan. El estado `sending` se apaga en el `finalize()` de la operación, de modo que un error no deja el diálogo bloqueado (punto 12 de las convenciones). Si el error trae mensaje del servidor (`ApiFailure.message`) se muestra ese; si no, un mensaje general. El error de la operación va junto a los botones y el del campo, bajo el campo (punto 13).

### 4. El foco inicial y el de retorno

- **Inicial:** el campo del motivo si lo hay; si no, **«Cancelar»**. Es el botón menos destructivo, y evita que Enter confirme una acción sin que la persona lo decida.
- **De retorno:** el servicio guarda el control que tenía el foco al abrir. Al cerrar, y **después del siguiente render** (para que la pantalla ya haya aplicado el resultado), lo restaura si sigue conectado al documento. Si no (suspender reemplaza «Advertir» y «Suspender» por «Restaurar»; aprobar una verificación quita la tarjeta), usa `returnFocus` de la configuración y, a falta de él, el encabezado `h1` de la pantalla, al que se le da `tabindex="-1"` para poder enfocarlo. En `admin-users`, `returnFocus` apunta al primer botón de la fila de esa cuenta.

### 5. El motivo

Un `textarea` propio del diálogo con `maxlength` (el de la acción: 1000 en las de moderación), un contador de caracteres restantes y el motivo **recortado** al enviarlo. Si es obligatorio y está vacío o en blanco no se envía: se marca `aria-invalid`, se enlaza el mensaje con `aria-describedby`, se muestra bajo el campo con `role="alert"` y el campo recibe el foco; el error desaparece al escribir. El diálogo nace vacío y descarta el motivo al cerrarse.

### 6. El toast: un servicio y un contenedor siempre presente

`ToastService` (en `core/feedback`) guarda una lista de toasts en una señal y expone `success(texto)`, `error(texto)`, `dismiss(id)` y la pausa y reanudación del cierre automático. Un éxito se cierra solo a los 5 segundos (el temporizador se pausa mientras el cursor o el foco están sobre él y retoma el tiempo restante); un fallo no se cierra solo. Se muestran **hasta tres**: al llegar uno más sale el éxito más antiguo y, si no hay ninguno, el toast más antiguo, de modo que un mensaje nuevo nunca se descarta.

`app-toast-host` (`shared/ui/toast-host`) se monta en `AppComponent`, junto al `router-outlet`, no en el layout, porque las pantallas administrativas y de autenticación no lo usan, y porque así un toast **sobrevive a una navegación** (registro envía al inicio de sesión justo después). Tiene **dos regiones siempre presentes**: una con `role="status"` para los éxitos y otra con `role="alert"` para los fallos; los lectores de pantalla anuncian bien un mensaje solo si su región ya existía en el DOM antes de que llegara. No toma el foco; cada toast tiene un botón de cierre. Se ubica abajo a la derecha y en pantallas estrechas ocupa todo el ancho.

Al tener éxito, el diálogo **cierra primero y avisa después**: un toast no puede aparecer sobre un diálogo modal abierto, porque este usa la capa superior del navegador.

### 7. Estilos y pantallas estrechas

Los estilos usan los tokens existentes; el botón de la acción es `app-button` con la variante `primary` o `danger`. Por debajo de unos 600 px el diálogo ocupa todo el ancho y los botones se apilan. No hay animaciones: son de #31. El único comportamiento sensible al movimiento (ninguno por ahora) se vincula a `prefers-reduced-motion`.

### 8. `/admin/users` como primer uso y como prueba de la API

La pantalla inyecta el servicio y reduce cada acción a una configuración. Se eliminan el `textarea` compartido, `message`, `reasonError`, `actionError` y `updatingAccountId`: con el diálogo modal la pantalla ya no necesita impedir acciones concurrentes. Al éxito aplica el resultado a la lista como hoy (suma uno al conteo al advertir; reemplaza la cuenta con la respuesta al suspender o restaurar). Los mensajes pasan a incluir el nombre («Se advirtió a Ana Torres.», «Se suspendió a …», «Se restauró a …»), que antes era un genérico «Cuenta actualizada.».

### 9. Documentación y guía de diseño

- `docs/frontend_conventions.md` gana el punto 14, el patrón de acciones sobre un registro, con el mismo contenido que el contexto de `openspec/config.yaml` y enlazando al spec `action-feedback`.
- La guía de diseño (`design-guide`, solo en desarrollo) gana una sección «Diálogo» y otra «Toast» con botones que abren cada variante (con motivo obligatorio, con motivo opcional, sin motivo, destructivo, con campos propios, que falla y que tiene éxito) y que lanzan un toast de éxito y uno de error. Sirve de catálogo para #41 y de prueba visual manual.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Modal para pedir y toast para informar (`config.yaml`, contexto) | Es el patrón que este change construye; la pantalla de cuentas lo adopta |
| Un patrón nuevo se documenta como estándar y se aplica en todo el alcance | Punto 14 de `frontend_conventions.md` y el spec `action-feedback`; el alcance es `admin-users` y el resto lo aplica #41 |
| Estado de carga con texto, `finalize()` y errores junto al campo y al botón (puntos 11 a 13) | El diálogo lo resuelve una sola vez: «Enviando…», `finalize()`, error del campo bajo el campo y error de la operación junto a los botones |
| Componente con `.ts`, `.html` y `.css` separados, una carpeta por componente (puntos 3 y 4) | `action-dialog` y `toast-host` en `shared/ui`; los servicios en `core/feedback` |
| Reutilizar componentes y servicios existentes (punto 7) | `app-button`, `ApiFailure`, los tokens de `globals.scss`; no se agrega ninguna dependencia |
| Un archivo de lógica, un archivo de prueba | `action-dialog.service.spec.ts`, `toast.service.spec.ts`, `action-dialog.component.spec.ts`, `toast-host.component.spec.ts` y el spec de `admin-users` |
| Formato de HTML y CSS | Prettier por sección y `format:check` al final |
| Contrato de la API | No aplica: ningún endpoint nuevo ni modificado |

No hay desviaciones del contrato ni de las convenciones.

## Risks / Trade-offs

- **[Escape dos veces en Chrome]** Con `cancel` cancelado, Chrome permite que una segunda pulsación de Escape sin interacción intermedia cierre igual el diálogo. → Se escucha también el evento `close` y, si ocurre con un envío en curso, se vuelve a abrir con `showModal()` conservando el estado. Las pruebas lo simulan con el evento, no con la tecla real; se confirma a mano en el recorrido final.
- **[La API puede quedarse corta para #41]** Reportes (acción y fecha de fin) y reportar (categoría) traen campos propios y reglas de validez. → `body` y `canConfirm` están en la API desde el principio y una prueba del servicio ejercita un diálogo con campos propios (la forma de los reportes) antes de que #41 dependa de ello.
- **[El control que abrió el diálogo desaparece]** Suspender cambia los botones de la fila. → `returnFocus` y, a falta de él, el encabezado; una prueba cubre cada una de las tres rutas del foco.
- **[Fugas de componentes dinámicos]** Un diálogo no destruido deja nodos en el `body` y listeners. → El servicio lo destruye al cerrar siempre, también al cancelar y al fallar; las pruebas comprueban que no queda ningún `<dialog>` en el documento al terminar cada caso.
- **[Cambian los textos de resultado de `/admin/users`]** Pasan de «Cuenta actualizada.» a mensajes con el nombre. → Es deliberado (el toast sale de la pantalla y debe bastarse solo); se actualizan los specs de la pantalla.
- **[Un toast no puede aparecer sobre un diálogo abierto]** Por la capa superior. → El diálogo se cierra antes de avisar; ningún flujo del alcance necesita un toast con el diálogo abierto.
- **[Los temporizadores del toast hacen frágiles las pruebas]** → El servicio recibe el tiempo como constante y sus pruebas usan temporizadores simulados (`fakeAsync`).

## Migration Plan

Solo frontend: sin migraciones ni configuración de producción; se despliega con el resto. Reversión: revertir el change, que restaura el `textarea` compartido de `/admin/users`.

## Open Questions

- Ninguna que cambie specs o tareas. Los textos exactos de la consecuencia de cada acción se fijan al implementar y los revisa quien opera la plataforma en el recorrido final.
