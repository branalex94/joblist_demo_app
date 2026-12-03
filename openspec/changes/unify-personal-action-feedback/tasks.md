# Tasks

Cada grupo deja su pantalla con las pruebas y el formato listos y el build en verde. Las pruebas de las pantallas migradas en #41 (por ejemplo `features/admin/pages/offers/admin-offers-page.component.spec.ts`) son la plantilla de cómo probar el diálogo y el toast. En cada prueba de error se simula una respuesta fallida y se comprueba que el indicador se apaga y la acción vuelve a estar disponible (punto 12 de las convenciones). Las rutas son relativas a `frontend/src/app/`.

## 1. El diálogo: motivo con obligatoriedad dinámica

- [x] 1.1 Cambiar `ActionDialogReason.required` en `core/feedback/action-dialog.model.ts` a `boolean | Signal<boolean>` y leerlo con una sola función en `shared/ui/action-dialog/action-dialog.component.ts` y en su plantilla (el «(opcional)» y la validación al confirmar). Verificar con el spec del componente: con una señal falsa muestra «(opcional)» y confirma vacío, con la señal en verdadero oculta «(opcional)», muestra el error bajo el campo al confirmar vacío y no envía; y que `/admin/users` sigue pasando con un booleano.
- [x] 1.2 Cubrir en `core/feedback/action-dialog.service.spec.ts` el caso de la señal que cambia mientras el diálogo está abierto. Documentar el cambio en el punto 14 de `docs/frontend_conventions.md` y verificar con `npm run format:check` y con la prueba del servicio.

## 2. Reportar (`app-report-action`)

- [x] 2.1 Reescribir `shared/ui/report-action/report-action.component.ts` y su plantilla: el botón abre el diálogo con título igual a `label`, la línea de consecuencia, la categoría en `body`, la explicación como motivo (1000 caracteres, `required` con `computed(() => category() === 'OTHER')`, «Indica de qué se trata») y `canConfirm` según la categoría; la categoría se reinicia en cada apertura. Verificar con el spec: categorías según el objetivo, botón deshabilitado sin categoría, «Otro» sin explicación sin llamar al servidor, explicación opcional, `POST /reports` con la categoría y la explicación recortada.
- [x] 2.2 Resultado: `201` cierra el diálogo, muestra el toast «Reporte enviado. Lo revisaremos y te avisaremos cuando se resuelva.» y sustituye el botón por el marcador «Reporte enviado · en revisión»; `REPORT_ALREADY_OPEN` se captura en el `run` y entrega un resultado `existing` con el toast «Ya reportaste esto y sigue en revisión.» y el marcador «Ya reportado · en revisión». Verificar con el spec: ambos casos, el marcador por instancia (dos acciones en la misma pantalla) y que no queda `outcome`.
- [x] 2.3 Errores dentro del diálogo: `VERIFIED_ACCOUNT_REQUIRED` y `CANNOT_REPORT_OWN_ACCOUNT` con sus textos, `400` con `details` de `category` o `explanation`, `404` y fallo sin respuesta; el diálogo sigue abierto con lo escrito y «Enviando…» se apaga con `finalize()`. Verificar con una prueba por error.
- [x] 2.4 Quitar `open`, `formError`, `categoryError`, `explanationError`, `outcome`, `submitting` y el formulario inline con sus estilos, y ajustar las pruebas de las tres pantallas que lo alojan (detalle de la oferta, `features/applications/pages/my-applications`, `features/applications/pages/employer-applications`). Verificar con `grep` (no quedan esas señales ni `<form` en el componente) y con esas suites.
- [x] 2.5 Ejecutar `npm run format` y verificar con `npm run format:check`.

## 3. Mis ofertas: cerrar una oferta

- [x] 3.1 En `features/offers/pages/my-offers/my-offers-page.component.ts`, «Cerrar oferta (vacante cubierta)» abre el diálogo «Cerrar la oferta «<título>»» sin motivo, con la consecuencia, `tone: 'danger'`, `returnFocus` a la tarjeta y el toast «Se cerró la oferta «<título>».»; la oferta se actualiza con la respuesta. Verificar con el spec: abre con la consecuencia y el foco en «Cancelar», cancelar no envía ni avisa, confirmar envía `POST /offers/{id}/close`, muestra «Vacante cerrada» y el toast, y deja de ofrecer «Editar» y «Cerrar oferta».
- [x] 3.2 Quitar `confirmingCloseId`, `closingId`, `closeError`, el bloque `close-confirm` de la plantilla y sus estilos. Verificar con `grep` y con una prueba de error: `OFFER_STATE_INVALID` deja el diálogo abierto con el mensaje y la oferta sin cambios, y el indicador se apaga.
- [x] 3.3 Ejecutar `npm run format` y verificar con `npm run format:check`.

## 4. Postulaciones recibidas

- [x] 4.1 En `features/applications/pages/employer-applications/employer-applications-page.component.ts`, «Aceptar» y «No seleccionar» abren el diálogo de confirmación sin motivo (títulos «Aceptar a <nombre>» y «No seleccionar a <nombre>», la consecuencia, `tone: 'danger'` en «No seleccionar» y los toasts «Se aceptó a <nombre>.» y «<nombre> quedó como «No seleccionada».»). Verificar con el spec: envía `ACCEPTED` o `REJECTED`, actualiza la tarjeta, cancelar no envía, y un error del servidor deja el diálogo abierto.
- [x] 4.2 «Marcar en revisión» y consultar el teléfono siguen siendo clics directos: el éxito de la primera muestra el toast «La postulación de <nombre> quedó en revisión.», el teléfono queda en la tarjeta sin toast y el fallo de cualquiera de las dos es un `toasts.error`. Verificar con el spec: éxito y fallo de cada una, y que la acción vuelve a estar disponible.
- [x] 4.3 Separar `loadError` (con `app-error-state`) de las acciones, quitar `error` y los indicadores que sobren, y no mostrar «Aún no se han recibido postulaciones.» tras un error de carga. Verificar con el spec que el error de carga no es un toast y que el foco va a la tarjeta o al encabezado tras decidir.
- [x] 4.4 Ejecutar `npm run format` y verificar con `npm run format:check`.

## 5. Formularios de página completa

- [x] 5.1 `/account`: el éxito pasa a `toasts.success('Tus cambios se guardaron.')`, se quita `successMessage` y el error del guardado queda junto al botón. Verificar con el spec de `features/auth/pages/account`: éxito con toast y sin mensaje fijo, error junto al botón con lo escrito conservado, y el indicador apagado tras el error.
- [x] 5.2 `/company-verification`: el éxito pasa a `toasts.success('La solicitud quedó pendiente de revisión.')`, el estado «En revisión» se conserva en la pantalla y se quita `successMessage`. Verificar con el spec de `features/auth/pages/company-verification`: éxito, error de campo bajo su campo y general junto al botón.
- [x] 5.3 `/publish-offer` y edición: el éxito pasa a `toasts.success('La oferta quedó en estado …')`, se quita `success` y aparece el enlace persistente «Ver mis ofertas» tras el primer guardado exitoso (señal `saved`). Verificar con el spec de `features/offers/pages/publish-offer`: toast tras publicar y tras editar, el enlace aparece solo después de guardar, y los errores no cambian.
- [x] 5.4 `/job-profile`: el éxito pasa a `toasts.success('Tu perfil laboral se guardó correctamente.')` y se quita `success`. Verificar con el spec de `features/profiles/pages/job-seeker-profile`: toast, sin mensaje fijo y error general encima del botón.
- [x] 5.5 Quitar los estilos que solo usaban los mensajes de éxito, ejecutar `npm run format` y verificar con `npm run format:check`.

## 6. Registro

- [x] 6.1 En `features/auth/pages/register/register-page.component.ts`, `verify` muestra `toasts.success('Teléfono verificado. Ya puedes iniciar sesión.')` y navega a `/login` en el mismo `next`; el aviso de reenvío pasa a `resendNotice` con `role="status"`; se quita `successMessage`. Verificar con el spec: navega a `/login` y el toast sigue en `ToastService` tras navegar, el reenvío deja el aviso en la pantalla sin toast, y un error de verificación o reenvío queda en la pantalla con el indicador apagado.
- [x] 6.2 Ejecutar `npm run format` y verificar con `npm run format:check`.

## 7. Ampliar la comprobación

- [ ] 7.1 En `frontend/scripts/check-action-feedback.mjs`: sumar `successMessage` y `outcome` a la regla de señales, las ocho pantallas nuevas a `COVERED_SCREENS` y las excepciones de `<textarea` de `publish-offer` y `job-seeker-profile` en `EXCEPTIONS` con su razón. Verificar ejecutándolo (pasa) y reintroduciendo un `successMessage` en una pantalla cubierta (falla con archivo y línea, y se revierte).
- [ ] 7.2 Ampliar `scripts/check-action-feedback.test.mjs`: los dos nombres nuevos, que un `<textarea` con excepción no falla pero otra regla del mismo archivo sí, y que una pantalla nueva sin excepción falla. Verificar con `node --test scripts/check-action-feedback.test.mjs`.
- [ ] 7.3 Actualizar el punto 14 de `docs/frontend_conventions.md` (la lista de pantallas cubiertas, los nombres que detecta y la nota de formularios de página completa, que deja de decir «hasta que se migre») y el catálogo de `/design-guide` con la variante de la obligatoriedad dinámica. Verificar leyendo el documento y que `/design-guide` muestra la variante.

## 8. Verificación e integración

- [ ] 8.1 Ejecutar la suite del frontend (`npm test`, que incluye la comprobación, y `ng build`) sin pruebas omitidas y `npm run format:check` sin archivos pendientes. Verificar que los tres terminan en verde.
- [ ] 8.2 Recorrido en el navegador con el backend: reportar una oferta y a su autor (con «Otro» y sin explicación), cerrar una oferta propia, aceptar y no seleccionar una postulación, guardar la cuenta, enviar la solicitud de verificación, publicar y editar una oferta (enlace «Ver mis ofertas»), guardar el perfil y registrarse hasta ver el toast en `/login`. Verificar en cada una el diálogo con teclado (foco atrapado, Escape, foco devuelto), el toast anunciado y que ningún mensaje fijo queda en la página.
- [ ] 8.3 Actualizar `docs/orden-de-implementacion.md` (#42 hecho y el siguiente cambio) y el bloque «Acciones sobre un registro» de `openspec/config.yaml` (el patrón anterior ya no sobrevive en ninguna pantalla). Verificar leyendo los dos archivos.

## Workflow follow-up

- Archivar el change tras la revisión y verificar que `moderation`, `job-offers`, `job-applications`, `job-seeker-profiles`, `user-auth` y `action-feedback` quedan sincronizados.
