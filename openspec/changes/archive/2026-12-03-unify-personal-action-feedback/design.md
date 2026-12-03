# Design

## Context

Motivación y alcance: ver `proposal.md`. Estado del código que condiciona el enfoque:

- `ActionDialogService.open(config)` (`core/feedback`) ya cubre casi todo: `reason`, `body` (campos propios con `let-busy="busy"`), `canConfirm`, `tone`, `run`, `successMessage` y `returnFocus`. El diálogo es dueño del envío, del error (`ApiFailure.message` o un mensaje general), del cierre bloqueado, del foco y del toast de éxito. Las pantallas migradas en #41 (`/admin/*`) son la referencia.
- **Un hueco:** `ActionDialogReason.required` es un `boolean` fijo (se lee en `action-dialog.component.ts` al confirmar y en la plantilla para mostrar «(opcional)»). Reportar necesita que la explicación sea obligatoria solo con la categoría «Otro (indicar)».
- `ToastService` solo tiene `success` y `error` y los toasts no llevan enlaces. «Ver mis ofertas» hoy va dentro del mensaje de éxito de `/publish-offer`.
- Las pantallas personales usan señales que la comprobación de #41 no detecta: `successMessage` (cuenta, verificación, registro), `success` (publicar, perfil; esta sí se detecta), `outcome` (reportar), `confirmingCloseId` y `closeError` (Mis ofertas) y `error`, que en las postulaciones recibidas mezcla el error de carga con el de cambiar el estado y el de consultar el teléfono.
- `JobApplication.updateStatus` solo admite `SUBMITTED` a `IN_REVIEW`, `ACCEPTED` o `REJECTED` e `IN_REVIEW` a `ACCEPTED` o `REJECTED`: aceptar y rechazar son terminales.
- `app-report-action` es un componente compartido que se usa en cuatro lugares (detalle de la oferta, dos veces, «Mis postulaciones» y postulaciones recibidas) y recibe `targetType`, `targetId`, `ownerAccountId`, `label` y `quiet`; no conoce el nombre del objetivo.

## Goals / Non-Goals

**Goals:**
- Que ninguna pantalla del frontend tenga ya una forma propia de pedir un dato de una acción por registro ni de informar su resultado.
- Que la comprobación de #41 cubra también estas pantallas y detecte los nombres que usan.

**Non-Goals:**
- Un toast con enlaces o acciones (el enlace «Ver mis ofertas» se resuelve en la pantalla).
- Migrar la recuperación de contraseña ni el mensaje de éxito del inicio de sesión: son instrucciones que se quedan.
- Cambiar endpoints, reglas de negocio o cuándo un dato es obligatorio.

## Decisions

### 1. `reason.required` acepta una señal
`ActionDialogReason.required` pasa de `boolean` a `boolean | Signal<boolean>`. El componente del diálogo lo lee con una función única (`isReasonRequired()`: `typeof required === 'function' ? required() : required`) tanto al confirmar como en la plantilla del «(opcional)». Es compatible con todas las pantallas existentes, que pasan un booleano. Reportar pasa una `computed(() => category() === 'OTHER')`.

*Alternativas descartadas:* poner la explicación como un campo propio en `body` (obligaría a duplicar el `<textarea`, su contador, su error y su foco, y a declarar una excepción en la comprobación); pasar siempre `required: true` y mover «solo con Otro» al `canConfirm` (el error «Indica de qué se trata» no saldría bajo el campo, que es lo que el spec pide).

### 2. Reportar es un diálogo con la categoría en `body` y la explicación como motivo
`app-report-action` conserva su `view()` (quién ve la acción) y sus entradas. Al pulsar el botón abre un diálogo con: título igual al texto del botón (`label`, por ejemplo «Reportar oferta»), la línea «El equipo de moderación lo revisará y recibirás un aviso cuando se resuelva.», un `body` con el selector de categoría (declarado en la plantilla del componente) y la explicación como `reason` (`maxLength` 1000, `required` dinámica, `missingMessage` «Indica de qué se trata»). `canConfirm` es `category() !== ''`, de modo que no hay error de categoría que mostrar: el botón no se habilita hasta elegirla. La categoría se reinicia en cada apertura.

El `run` llama a `ReportsApiService.create` y traduce dos errores para conservar sus textos: `VERIFIED_ACCOUNT_REQUIRED` a «Verifica tu cuenta para reportar.» y `CANNOT_REPORT_OWN_ACCOUNT` a «No puedes reportar tu propia cuenta.», relanzando un `ApiFailure` con ese mensaje. Los demás errores muestran el mensaje del servidor, o el general del diálogo si no hubo respuesta.

*Alternativa descartada:* un diálogo por objetivo con el nombre de la oferta o de la cuenta en el título. El componente no conoce el nombre y pasarlo exige cambiar los cuatro lugares donde se usa; el texto del botón ya nombra la acción y el objetivo.

### 3. «Ya reportado» es un resultado, no un error; y el marcador persiste
`REPORT_ALREADY_OPEN` se captura en el `run` (como las decisiones obsoletas de verificaciones en #41) y se entrega como un resultado `existing`; el diálogo se cierra y el toast dice «Ya reportaste esto y sigue en revisión.». El componente guarda `reported = signal<'sent' | 'existing' | null>(null)` y, en lugar del botón, muestra un marcador («Reporte enviado · en revisión» o «Ya reportado · en revisión», con `role="status"` solo al aparecer). Reemplaza a `outcome`: es contenido persistente (la persona vuelve a la pantalla y ve que ya lo reportó) y conserva la protección contra reportar dos veces. Cada instancia del componente tiene su propio marcador, de modo que reportar la oferta no oculta «Reportar al autor».

### 4. Cerrar una oferta propia y decidir una postulación son confirmaciones sin motivo
Ambas usan `dialogs.open` sin `reason` ni `body`: el servicio ya da el foco inicial a «Cancelar» y el tono destructivo se pasa con `tone: 'danger'`.

- **Mis ofertas:** «Cerrar la oferta «X»», con la consecuencia (las postulaciones abiertas pasan a «Oferta cerrada» y no se deshace). Se eliminan `confirmingCloseId`, `closingId` y `closeError`; el error del servidor queda dentro del diálogo.
- **Postulaciones recibidas:** «Aceptar a <nombre>» y «No seleccionar a <nombre>», con la consecuencia (el estado pasa a «Aceptada» o «No seleccionada», no se puede cambiar y la persona lo ve en «Mis postulaciones»). El botón se llama «No seleccionar», como hoy. «Marcar en revisión» queda como clic directo: su `subscribe` muestra un toast de éxito o, si falla, `toasts.error`. Lo mismo la consulta del teléfono, que deja el teléfono en la tarjeta (contenido persistente) y avisa solo si falla.

*Alternativa descartada:* un diálogo también para «Marcar en revisión». Es un paso intermedio que no cierra la postulación; un diálogo más ahí solo añade fricción.

### 5. El error de las postulaciones recibidas deja de ser una sola señal
`error` se divide: `loadError` (carga, se queda en la pantalla con `app-error-state`) y los errores de las acciones directas, que van a `toasts.error` (`role="alert"`, no se cierra solo). Se conserva el `finalize()` de cada llamada y el estado `updatingApplicationId` para deshabilitar la fila mientras una acción directa está en curso.

### 6. Los formularios de página completa: éxito al toast, error junto al botón
`/account`, `/company-verification`, `/publish-offer` y `/job-profile` no son acciones sobre un registro: no llevan diálogo. En cada una, el éxito pasa a `ToastService.success` con el mismo texto y se eliminan `successMessage` y `success`; los errores de campo y el general junto al botón (punto 13) no cambian. `/company-verification` conserva el estado de la verificación en la pantalla, que ya es contenido persistente.

`/publish-offer` y su edición conservan el enlace «Ver mis ofertas» como enlace persistente que aparece tras el primer guardado exitoso (una señal `saved`), porque el toast no lleva enlaces. No se navega a `/my-offers`: sería un cambio de comportamiento que el spec no pide.

*Alternativa descartada:* agregar un enlace o una acción al toast. Cambia el servicio compartido para una sola pantalla y el toast no debe contener elementos interactivos que roben el foco.

### 7. Registro: el éxito del teléfono sobrevive a la navegación; el reenvío se queda
`verify` muestra `toasts.success('Teléfono verificado. Ya puedes iniciar sesión.')` y navega a `/login` en el mismo `next`, sin esperar a `complete` (el toast es del servicio raíz y sobrevive). El aviso de reenvío pasa a una señal `resendNotice` mostrada con `role="status"` junto al formulario del código: es una instrucción escrita para no revelar si el número existe y debe poder releerse. `successMessage` desaparece.

### 8. La comprobación amplía su lista y sus nombres
En `frontend/scripts/check-action-feedback.mjs`: la regla de señales suma `successMessage` y `outcome` (`/\b(?:message|success|successMessage|formMessage|reasonError|outcome)\s*=\s*signal\b/`); `COVERED_SCREENS` suma `features/offers/pages/my-offers`, `features/applications/pages/employer-applications`, `shared/ui/report-action`, `features/auth/pages/account`, `features/auth/pages/company-verification`, `features/auth/pages/register`, `features/offers/pages/publish-offer` y `features/profiles/pages/job-seeker-profile`; y `EXCEPTIONS` declara los `<textarea` que no son un motivo de `publish-offer` (descripción y responsabilidades) y `job-seeker-profile` (habilidades, experiencia y presentación), con su razón. La excepción es por archivo y regla, así que esos archivos siguen sujetos a las demás reglas. Las pruebas del script se amplían (los nombres nuevos y una excepción). Se hace al final, cuando todas las pantallas cumplen, para que el build no se rompa entre commits.

### 9. Orden del trabajo
El diálogo (1) va primero porque reportar depende de él; después reportar (2, el más grande, con cuatro pantallas anfitrionas), cerrar una oferta (3), postulaciones (4), los formularios (5), el registro (6) y la comprobación (7). Cada grupo deja su pantalla con sus pruebas verdes.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Spec `action-feedback` y punto 14 de las convenciones | Toda acción sobre un registro (cerrar, aceptar, no seleccionar, reportar) usa `ActionDialogService`; todo resultado, `ToastService`. No se crea otro componente. |
| Puntos 11, 12 y 13 | `finalize()` en cada llamada; error de campo bajo el campo y general junto al botón en los formularios que se tocan; cada indicador con una prueba que simula un error. |
| Servicio compartido | El único cambio es `reason.required: boolean \| Signal<boolean>`, compatible, con su requisito y escenario en `action-feedback` y su prueba en el spec del diálogo. |
| `openspec/config.yaml`: «Acciones sobre un registro» | Con este change el patrón anterior desaparece de las pantallas; el bloque se actualiza en el grupo de verificación. |
| Contrato de la API | Sin cambios: ningún endpoint ni modelo se toca. |
| Convención Angular (standalone con TS, HTML y CSS externos) | No se crean pantallas. |
| Formato con Prettier | Cada grupo que toque `.html` o `.css` ejecuta `npm run format`. |
| Cada archivo de lógica con su prueba | Los componentes y el script ya tienen `.spec.ts` o `.test.mjs`, que se reescriben o amplían. |
| Patrón documentado | La lista de pantallas cubiertas y la regla ampliada se documentan en el spec `action-feedback` y en el punto 14. |

No hay desviaciones.

## Risks / Trade-offs

- **[`app-report-action` está en cuatro lugares y su prueba cubre un formulario inline]** → se reescribe su prueba primero y se ajustan las pruebas de las tres pantallas anfitrionas que la usan; la entrada del componente no cambia, así que las plantillas anfitrionas no se tocan.
- **[Un diálogo `<dialog>` modal dentro de un componente compartido que se instancia varias veces]** → solo uno puede estar abierto a la vez (es modal) y cada instancia mantiene su categoría y su marcador; la prueba abre dos instancias en la misma pantalla.
- **[Perder el enlace «Ver mis ofertas» del mensaje]** → queda como enlace persistente tras guardar y se prueba que no aparece antes del primer guardado.
- **[Un toast sobre un `<dialog>` abierto]** → el servicio ya cierra el diálogo antes de avisar; las acciones directas (marcar en revisión) no tienen diálogo.
- **[`/register` navega y muestra el toast en `/login`]** → se prueba con el `Router` simulado y el servicio real que el toast sigue en el servicio tras navegar; el recorrido en el navegador lo confirma.
- **[Coordinación con #39 y #30]** → #39 espera a este change en «Mis ofertas» y las postulaciones; si #30 va primero, los títulos y mensajes se ajustan a sus rótulos.

## Migration Plan

Solo frontend, sin datos ni configuración de producción. Una pantalla por grupo y un commit por grupo, con el build en verde en cada uno; la comprobación ampliada va al final. Para revertir basta revertir el commit de la pantalla.
