# Tasks

## 1. Indicadores con finalize()

- [x] 1.1 En `publish-offer-page.component.ts`, apagar `categoriesLoading`, `saving` y `loading` con `finalize()` en las suscripciones de categorías, guardado y carga de la oferta que se edita, quitando los `set(false)` de `complete` y `error`; verificar con `publish-offer-page.component.spec.ts` (tras un error del guardado el botón vuelve a «Enviar a revisión» y se habilita; tras un error al cargar la oferta en edición desaparece «Cargando formulario…»; tras un error de categorías se apaga su indicador).
- [x] 1.2 En `job-seeker-profile-page.component.ts`, apagar `loading` y `saving` con `finalize()` en la carga y el guardado; verificar con `job-seeker-profile-page.component.spec.ts` (tras un error de `GET /profiles/me` desaparece el estado de carga y los campos y el botón dejan de estar deshabilitados por la carga; sin perfil el formulario queda vacío y habilitado; tras un error del guardado el botón vuelve a habilitarse).

## 2. Rango salarial

- [x] 2.1 Crear `features/offers/validators/salary-range.validator.ts` (validador de grupo con la clave `salaryRange`, que trata `''`, `null` y `undefined` como vacío) y su `salary-range.validator.spec.ts`; verificar con el spec (mínimo mayor que el máximo es inválido; iguales, menor, solo uno o ninguno son válidos; valores `null` de un `input type="number"` borrado).
- [x] 2.2 Aplicar el validador al formulario de `publish-offer-page`, mostrar «El salario mínimo no puede superar al máximo.» bajo la fila de salarios cuando el grupo tiene `salaryRange` y uno de los dos campos fue tocado o modificado, y marcar los controles como tocados tras cargar una oferta en edición; formatear con Prettier; verificar con `publish-offer-page.component.spec.ts` (mensaje visible y botón deshabilitado con mínimo mayor que máximo, ninguna solicitud enviada, el mensaje desaparece al corregir, con un solo salario el formulario se envía) y `npm run format:check`.

## 3. Ubicación de errores en el formulario de ofertas

- [x] 3.1 En `publish-offer-page`, separar `loadError` (categorías, oferta en edición y «Tus ofertas», arriba de la página) de `formError` y `fieldErrors` (envío); mapear `details` cuyo `field` es un control a `fieldErrors`, `SALARY_RANGE_INVALID` a la clave `salaryRange` y el resto a `formError`; limpiar todo al reenviar y el error de un campo al cambiar su valor; verificar con `publish-offer-page.component.spec.ts` (un `400 VALIDATION_FAILED` con `details` de `contactEmail` se muestra bajo ese campo; `SALARY_RANGE_INVALID` bajo los salarios y no arriba; un `409` y un fallo de red junto al botón; un nuevo envío y la edición del campo limpian sus errores).
- [x] 3.2 Reordenar la plantilla de `publish-offer-page`: errores de carga arriba; bajo cada campo obligatorio su mensaje de validación propia cuando está tocado e inválido o su error del servidor (`<span class="field-error" role="alert">`); encima del botón `formError`, el enlace «Verificar mi empresa» y el mensaje de éxito (`role="status"`); copiar la regla `.field-error` de `account-page.component.css`; formatear con Prettier; verificar con `publish-offer-page.component.spec.ts` (el error general, `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` con su enlace y el éxito aparecen inmediatamente antes del botón y no al inicio de la página; un campo obligatorio tocado y vacío muestra su mensaje) y `npm run format:check`.

## 4. Ubicación de errores en el perfil laboral

- [ ] 4.1 En `job-seeker-profile-page`, separar `loadError` (arriba) de `formError` y `fieldErrors` (guardado) con el mismo mapeo de `details` que la tarea 3.1, limpiando al reenviar y al cambiar el campo; mostrar bajo `skills`, `experience`, `bio` y `skillTypes` su mensaje de validación propia o del servidor, y encima del botón `formError` y el éxito; copiar la regla `.field-error`; formatear con Prettier; verificar con `job-seeker-profile-page.component.spec.ts` (un `400 VALIDATION_FAILED` con `details` de `skills` bajo ese campo; un error general y el éxito inmediatamente antes del botón; un campo tocado y vacío muestra su mensaje; la edición del campo limpia su error del servidor) y `npm run format:check`.

## 5. Documentación y verificación final

- [ ] 5.1 Registrar `fix-offer-form-error-handling` en `docs/orden-de-implementacion.md` (Ola 2, hito A, antes de `add-my-offers-page`, sin dependencias duras) y actualizar «Estado actual»; verificar releyendo el documento.
- [ ] 5.2 Ejecutar `ng test` y `ng build` (desarrollo y producción) sin pruebas omitidas, `npm run format:check` sin archivos pendientes y la suite del backend sin cambios, y comprobar que no se modificó ningún controlador; recorrer en el navegador (con `ng serve` o tras reconstruir el contenedor `frontend`) la edición de una oferta de Dev Completo con un mínimo mayor que el máximo, su corrección y el guardado, un fallo de red simulado al guardar, y el guardado del perfil laboral con un error simulado.

## Workflow follow-up

- Archivar el change con `/opsx:archive` cuando se aprueben las pruebas; sincroniza los requisitos agregados de `job-offers` y `job-seeker-profiles`.
- Después, `add-my-offers-page`.
