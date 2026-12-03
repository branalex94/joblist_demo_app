# Design

## Context

Motivación y alcance: ver `proposal.md`. Estado del código que condiciona el enfoque:

- `ActionDialogService.open(config)` (`core/feedback`) ya ofrece lo que hace falta: `reason` (obligatorio u opcional, con `maxLength` y `missingMessage`), `body` (un `TemplateRef` para campos propios, enlazado con `let-busy="busy"`), `canConfirm` (una señal), `tone`, `run`, `successMessage` y `returnFocus`. Devuelve un `Observable` que emite el resultado una vez y completa sin emitir al cancelar. `/admin/users` es la pantalla de referencia.
- Las cuatro pantallas tienen la misma forma: una señal por cosa (`reason`, `message`, `confirming*`, `submitting*`) y las plantillas con un bloque inline por tarjeta. Cada una usa `AdminApiService`, que no cambia.
- Los límites del motivo vienen del servidor: 1000 caracteres en ofertas y reportes y **500 en verificaciones y revocaciones** (`ReviewCompanyVerificationRequest`, `RevokeCompanyVerificationRequest`).
- Las pruebas de las pantallas están escritas contra el formulario inline y la señal `message`; `admin-users-page.component.spec.ts` ya muestra cómo probar el diálogo y el `ToastService`.
- `frontend` usa Karma/Jasmine en el navegador: una prueba de `ng test` **no puede leer los archivos del proyecto**, así que la comprobación contra el regreso al patrón anterior no puede ser una prueba de Karma.

## Goals / Non-Goals

**Goals:**
- Que las cuatro pantallas no tengan ya ninguna forma propia de pedir un motivo ni de informar un resultado.
- Que el patrón anterior no pueda volver a esas pantallas sin que el build falle.

**Non-Goals:**
- Cambiar `ActionDialogService`, el toast o cualquier endpoint.
- Paginar o filtrar los listados (#39); las tarjetas se migran una sola vez antes de eso.
- Cubrir las pantallas personales (`unify-personal-action-feedback`).

## Decisions

### 1. Cada decisión es una llamada a `dialogs.open`, y la pantalla no guarda estado de la interacción
Cada acción construye su configuración en un método (como `warn`, `suspend` y `restore` de `/admin/users`) y se suscribe al resultado para actualizar la lista. Desaparecen `pendingAction`, `reason`, `formMessage`, `submitting*`, `actionError`, `reasons`, `reasonMissingId`, `confirmingId`, `revokingId` y `revokeError`: los gestiona el diálogo.

*Alternativa descartada:* un componente de diálogo por pantalla. El servicio existe justamente para que la pantalla solo describa la acción.

### 2. «Resolver» un reporte usa `body` y `canConfirm`; «Descartar» solo el motivo
El selector «Acción al resolver» y la fecha de fin son campos propios del diálogo de resolver, declarados en una `<ng-template>` de la pantalla y enlazados a dos señales (`action`, `suspensionEnd`) que se reinician en cada apertura, de modo que lo escrito para un reporte no pasa a otro. `canConfirm` es una `computed`: falso si la acción elegida es `SUSPEND` y la fecha, aunque opcional, ya pasó (el servidor la rechaza con `SUSPENSION_END_INVALID`; deshabilitar el botón evita el viaje, pero el error del servidor sigue mostrándose dentro del diálogo si llega). «Descartar» abre un diálogo sin `body`.

Las opciones del selector salen de `actionsFor(report)`, que ya existe y se conserva con sus pruebas. El título nombra el objetivo con el resumen que ya trae el reporte (`report.target`) y cae en el número del reporte si no lo trae.

*Alternativa descartada:* un solo diálogo con «Resolver» y «Descartar» como botones. El diálogo compartido tiene un único botón de acción; dos botones obligarían a ampliarlo para un solo caso.

### 3. Una decisión que ya no aplica se informa como éxito informativo, no como error del diálogo
Verificaciones hoy, ante `VERIFICATION_REQUEST_NOT_PENDING`, `VERIFICATION_REQUEST_NOT_FOUND` y `VERIFICATION_NOT_REVOCABLE`, retiran la fila y lo informan. Con el diálogo, un error de `run` lo dejaría abierto para reintentar algo que ya no se puede hacer. Por eso el `run` de esas dos acciones captura esos `code` con `catchError` y devuelve un resultado `{ stale: true }`; `successMessage` devuelve «La solicitud ya no está pendiente.» o «La verificación ya no estaba vigente.» según el resultado, y la pantalla retira la fila. El toast es de estado (`role="status"`): la persona no hizo nada mal y la lista queda correcta.

Ofertas y reportes **no** lo hacen: ahí el error del servidor (por ejemplo `OFFER_STATE_INVALID`) se queda en el diálogo, como en `/admin/users`, y la persona cancela para volver a la lista. No hay una regla de retirar la fila que la especificación actual pida.

### 4. Los textos y los límites viven en la pantalla, no en el servicio
Cada acción declara `title`, `description`, `confirmLabel`, `tone`, `reason.missingMessage` y `successMessage`. Reglas fijas para que el conjunto sea coherente: el título es «<Acción> <registro>» (ver los specs), `tone: 'danger'` en rechazar, cerrar, revocar, suspender y desactivar, y el máximo es el del servidor (1000, salvo 500 en verificaciones). El texto «Escribe el motivo de la decisión.» de ofertas se conserva.

### 5. Categorías: crear sigue siendo un formulario; renombrar y desactivar pasan al diálogo
Crear no es una acción sobre un registro: se queda como formulario con su botón, pero su resultado va al toast y su error junto al botón (punto 13 de las convenciones), no en la señal `message` compartida. Renombrar usa `body` con un campo «Nombre» (precargado con el nombre actual, 80 caracteres como el campo de crear) y `canConfirm` falso si está vacío o no cambió; sin `reason`. Desactivar usa un diálogo sin `reason` ni `body`: el foco inicial en «Cancelar» y el botón destructivo ya vienen del servicio. Se retira `window.prompt`.

*Alternativa descartada:* dejar `window.prompt`, como suponía el proposal anterior. No se puede estilizar, no muestra errores del servidor, no devuelve el foco y rompe el patrón de este change.

### 6. Carga y resultado dejan de compartir señal
`/admin/reports`, `/admin/company-verifications` y `/admin/categories` guardan el error de carga en la misma `message` que el resultado. Cada una pasa a una señal `loadError` mostrada con `app-error-state` junto al listado (como `/admin/users` y `/admin/offers`), con la opción de reintentar. Los indicadores de carga se apagan con `finalize()` (punto 12), lo que corrige `admin/categories`, que hoy lo hace en `complete`.

### 7. El foco vuelve a la fila
Aprobar, rechazar, cerrar y revocar quitan la tarjeta de la lista, y ocultar o restaurar cambian sus botones; el control que abrió el diálogo deja de existir. Cada pantalla pasa `returnFocus` con el primer botón de la fila siguiente o, si no queda ninguna, nada (el servicio cae en el encabezado). Se reutiliza el selector `article[data-…-id]` de `/admin/users`.

### 8. La comprobación contra el regreso es un script de Node con sus propias pruebas
`frontend/scripts/check-action-feedback.mjs` recorre las plantillas y los componentes de las pantallas cubiertas y falla con archivo y línea ante un `<textarea`, una señal `message|success|formMessage|reasonError`, o `window.prompt|confirm`. La lista de pantallas es una constante del script (un solo lugar). Se ejecuta en `npm test` mediante `pretest` y tiene pruebas con `node:test` sobre cadenas (`findViolations(source, kind)` es una función pura), de modo que no depende de Karma.

*Alternativas descartadas:* una regla de ESLint (el proyecto no usa ESLint y habría que agregarlo y configurarlo para una sola regla); una prueba de Karma con `fetch` de los fuentes (Karma no sirve los fuentes de la aplicación); una regla de revisión sin prueba (se olvida, justo lo que la decisión quería evitar).

`unify-personal-action-feedback` agrega sus pantallas a la constante.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Spec `action-feedback` y punto 14 de las convenciones | Toda acción sobre un registro usa `ActionDialogService`; todo resultado, `ToastService`. No se crea otro componente. |
| Puntos 11, 12 y 13 de las convenciones | Los indicadores se apagan con `finalize()`; el error de carga queda junto al listado; el error de un campo bajo el campo y el de la operación junto a los botones del diálogo; el de crear una categoría junto a su botón. Cada uno tiene una prueba que simula un error. |
| `openspec/config.yaml`: «Acciones sobre un registro» | Se migran las cuatro pantallas de moderación que quedaban; sigue vigente el patrón anterior solo en las personales hasta `unify-personal-action-feedback`. |
| Contrato de la API | Sin cambios: ningún endpoint ni modelo se toca; `AdminApiService` se usa tal cual. |
| Convención Angular: pantallas standalone con TS, HTML y CSS externos | No se crean pantallas; solo se editan las existentes. |
| Formato con Prettier | Cada grupo de tareas que toque `.html` o `.css` ejecuta `npm run format`. |
| Cada archivo de lógica con su archivo de prueba | Los cuatro componentes ya tienen `.spec.ts` y se reescriben; el script de comprobación tiene `check-action-feedback.test.mjs`. |
| Patrón nuevo documentado | La comprobación se documenta en el spec `action-feedback` y en el punto 14 de `docs/frontend_conventions.md`. |

No hay desviaciones.

## Risks / Trade-offs

- **[Reescribir las pruebas de cuatro pantallas es lo más costoso]** → una pantalla por grupo de tareas, cada una con sus pruebas verdes antes de pasar a la siguiente; la prueba de `/admin/users` sirve de plantilla.
- **[El selector de acción y la fecha dentro del diálogo son el único uso de `body` con estado propio]** → si el diálogo no los soporta bien (foco, enlace con las señales), se corrige el servicio en este change y se agrega esa variante al catálogo de `/design-guide`.
- **[Una regex puede dar falsos positivos]** (un `<textarea` de contenido que no es un motivo, o una señal `message` legítima) → la comprobación cubre solo pantallas donde todo `textarea` es un motivo y ninguna señal `message` es legítima; si aparece un caso, se agrega una excepción con motivo en la misma constante.
- **[Toast de «ya no está pendiente» con `role="status"`]** → es informativo; si se quisiera un énfasis mayor se resuelve en un cambio del toast, no aquí.
- **[Coordinación con #39 y #30]** → #39 no empieza hasta archivar este change; #30 cambia textos: si va primero, los títulos y mensajes de este change se ajustan a sus rótulos.

## Migration Plan

Solo frontend, sin datos ni configuración de producción. Se hace pantalla por pantalla en commits separados y el build pasa en cada uno. Para revertir basta revertir el commit de la pantalla; la comprobación se agrega al final, cuando las cuatro cumplen.
