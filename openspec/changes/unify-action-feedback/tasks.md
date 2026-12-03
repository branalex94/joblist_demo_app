# Tasks

Cada grupo deja su pantalla con las pruebas y el formato listos y el build en verde. Los componentes y las pruebas viven en `frontend/src/app/features/admin/pages/`; `admin-users-page.component.spec.ts` es la plantilla de cómo probar el diálogo y el toast. En cada prueba de error se simula una respuesta fallida y se comprueba que el indicador se apaga y la acción vuelve a estar disponible (punto 12 de las convenciones).

## 1. Ofertas (`/admin/offers`)

- [x] 1.1 Reemplazar el formulario inline por `ActionDialogService` en aprobar, rechazar, ocultar, restaurar y cerrar: título «<Acción> la oferta «<título>»», motivo obligatorio de 1000 caracteres con «Escribe el motivo de la decisión.», consecuencia (la de cerrar avisa de las postulaciones y que no se deshace, con `tone: 'danger'`), `returnFocus` a la fila y toast por acción. Verificar con el spec del componente: abre con la acción y la oferta, valida el motivo bajo el campo, cierra y muestra el toast al tener éxito, y actualiza o retira la tarjeta según el filtro.
- [x] 1.2 Quitar `pendingAction`, `reason`, `formMessage`, `message`, `submittingOfferId` y `actionError`, el bloque inline de la plantilla y sus estilos; el error de carga queda como `loadError`. Verificar con `grep` que no quedan esas señales ni `<textarea` en la pantalla.
- [x] 1.3 Pruebas de error: el servidor responde `OFFER_STATE_INVALID` → el diálogo sigue abierto con el mensaje y el motivo, y la oferta no cambia; falla sin respuesta → mensaje general y reintento; el botón y «Enviando…» vuelven a estar disponibles. Verificar con esas pruebas en `ng test`.
- [x] 1.4 Ejecutar `npm run format` en `frontend` y verificar con `npm run format:check`.

## 2. Reportes (`/admin/reports`)

- [x] 2.1 «Descartar» abre un diálogo sin campos propios y con el motivo obligatorio de 1000 caracteres («Escribe el motivo de la resolución.»); título «Descartar el reporte de <objetivo>» (o el número del reporte si no hay resumen); toast «Reporte descartado.». Verificar con el spec: envía `DISMISS` sin `action`, retira el reporte y no deja el motivo para otro reporte.
- [x] 2.2 «Resolver» abre un diálogo con `body` (selector «Acción al resolver» con `actionsFor(report)` y, con «Suspender la cuenta», la fecha de fin opcional), dos señales que se reinician en cada apertura y un `canConfirm` que se desactiva con una fecha ya pasada. Toast «Reporte resuelto.». Verificar con el spec: sin acción, con `HIDE`, con `SUSPEND` con y sin fecha (`suspendedUntil` ISO-8601 UTC o nulo) y el botón deshabilitado con una fecha pasada.
- [x] 2.3 Quitar el `textarea` compartido, `reason`, `reasonError`, `resolvingReportId`, `selectedActions`, `suspensionEnds` y `message`; el error de carga pasa a `loadError` con `app-error-state` y reintento; el contacto conserva su estado y su error junto al botón. Verificar con el spec que abrir el contacto sigue funcionando y que el error de carga no es un toast.
- [x] 2.4 Pruebas de error: `OFFER_STATE_INVALID` al resolver con acción → el diálogo sigue abierto con el mensaje, el motivo y los campos propios, y el reporte sigue en la lista; el indicador se apaga con `finalize()`. Verificar con esas pruebas.
- [x] 2.5 Ejecutar `npm run format` y verificar con `npm run format:check`.

## 3. Verificaciones de empresa (`/admin/company-verifications`)

- [x] 3.1 Aprobar y rechazar en el diálogo: «Aprobar a <empresa>» con motivo opcional y «Rechazar la solicitud de <empresa>» con motivo obligatorio («Escribe el motivo del rechazo.»), ambos de 500 caracteres; el motivo opcional llega como `undefined` si está vacío. Verificar con el spec: los tres casos del servidor (aprobar sin motivo, con motivo y rechazar con motivo), los toasts «Se aprobó a …» y «Se rechazó la solicitud de …» y que se retira la solicitud.
- [x] 3.2 Revocar en el diálogo «Revocar la verificación de <empresa>» con la consecuencia (pierde el rol y sus ofertas activas quedan inactivas), motivo obligatorio de 500 caracteres («Escribe el motivo de la revocación.») y `tone: 'danger'`. Verificar con el spec: sin motivo no envía, con motivo envía recortado y muestra el toast.
- [x] 3.3 Decisiones que ya no aplican: el `run` captura `VERIFICATION_REQUEST_NOT_PENDING`, `VERIFICATION_REQUEST_NOT_FOUND` y `VERIFICATION_NOT_REVOCABLE`, devuelve el resultado `stale`, y la pantalla retira la fila y muestra «La solicitud ya no está pendiente.» o «La verificación ya no estaba vigente.». Verificar con una prueba por código.
- [x] 3.4 Quitar los campos de motivo de la tarjeta, `reasons`, `reasonMissingId`, `reviewingId`, `confirmingId`, `revokingId`, `revokeError`, `message` y el bloque de confirmación inline con sus estilos; el error de carga pasa a `loadError` con reintento. Verificar con `grep` y con una prueba de que la carga fallida muestra el error en la pantalla y no en un toast.
- [x] 3.5 Pruebas de error: un fallo distinto de los anteriores deja el diálogo abierto con el mensaje y el motivo; los indicadores se apagan. Verificar con esas pruebas.
- [x] 3.6 Ejecutar `npm run format` y verificar con `npm run format:check`.

## 4. Categorías (`/admin/categories`)

- [x] 4.1 Crear: éxito con el toast «Se creó la categoría «<nombre>».», error junto al botón con el nombre conservado, e indicador apagado con `finalize()` en lugar de `complete`. Verificar con el spec: éxito, error del servidor y el botón de nuevo disponible tras el error.
- [x] 4.2 Renombrar en el diálogo «Renombrar la categoría «<nombre>»» con un campo «Nombre» propio (80 caracteres, precargado) y `canConfirm` falso si está vacío o igual al actual, sin motivo; quitar `window.prompt`. Verificar con el spec: envía el nombre recortado, reordena la lista, toast «Se renombró la categoría «<nombre nuevo>».» y el error del servidor queda en el diálogo.
- [x] 4.3 Desactivar en el diálogo «Desactivar la categoría «<nombre>»» sin motivo ni campos, con la consecuencia, el foco inicial en «Cancelar» y `tone: 'danger'`; toast «Se desactivó la categoría «<nombre>».». Verificar con el spec: no envía nada hasta confirmar y la categoría pasa a «Inactiva» sin el botón.
- [x] 4.4 Separar `loadError` (con `app-error-state` y reintento) de las acciones y quitar `message`, `updatingCategoryId` y `updateCategory`. Verificar con el spec que un error de carga no es un toast y que ninguna señal `message` queda.
- [x] 4.5 Ejecutar `npm run format` y verificar con `npm run format:check`.

## 5. Comprobación contra el regreso al patrón anterior

- [ ] 5.1 Crear `frontend/scripts/check-action-feedback.mjs` con `findViolations(source, kind)` (función pura) y la lista de pantallas cubiertas (`/admin/users`, `/admin/reports`, `/admin/offers`, `/admin/company-verifications`, `/admin/categories`) como una constante; falla con archivo y línea ante `<textarea`, `message|success|formMessage|reasonError` y `window.prompt|confirm`. Verificar ejecutándolo: pasa en el árbol actual y falla al reintroducir un `<textarea` en una pantalla cubierta (y se revierte).
- [ ] 5.2 Crear `frontend/scripts/check-action-feedback.test.mjs` con `node:test`: una plantilla y un componente que incumplen cada regla, otros que cumplen (con `loadError` y un campo que no es un motivo) y una pantalla fuera de la lista que no se comprueba. Verificar con `node --test scripts`.
- [ ] 5.3 Enganchar la comprobación en `npm test` con `pretest` (el script y `node --test scripts`). Verificar con `npm test` que corre antes de Karma y que falla si hay una violación.
- [ ] 5.4 Documentar la comprobación en el punto 14 de `docs/frontend_conventions.md` (qué prohíbe, cómo agregar una pantalla a la lista y cómo declarar una excepción) y el ejemplo de campos propios con `body` (el selector y la fecha de resolver un reporte); si el diálogo con campos propios no está en `/design-guide`, agregarlo. Verificar con la lectura del documento y que `/design-guide` muestra la variante.

## 6. Verificación e integración

- [ ] 6.1 Ejecutar la suite del frontend (`npm test` con la comprobación, y `ng build`) sin pruebas omitidas y `npm run format:check` sin archivos pendientes. Verificar que los tres comandos terminan en verde.
- [ ] 6.2 Recorrido en el navegador de cada pantalla: ofertas (aprobar y cerrar), reportes (resolver con acción, con fecha y descartar), verificaciones (aprobar, rechazar y revocar) y categorías (crear, renombrar y desactivar). Verificar en cada una el diálogo con teclado (foco atrapado, Escape, foco devuelto), el toast anunciado y que ningún mensaje fijo queda en la página.
- [ ] 6.3 Actualizar `docs/orden-de-implementacion.md` (#41 pasa a dos changes: este queda hecho y `unify-personal-action-feedback` es el siguiente, antes de #16, #26 y #38) y el bloque «Acciones sobre un registro» de `openspec/config.yaml` (el patrón anterior sigue vigente solo en las pantallas personales). Verificar leyendo los dos archivos.

## Workflow follow-up

- Archivar el change tras la revisión y verificar que `moderation`, `user-auth` y `action-feedback` quedan sincronizados.
- Continuar con `/opsx:propose unify-personal-action-feedback`.
