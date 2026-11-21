# Design

## Context

- `PublishOfferPageComponent` (`features/offers/pages/publish-offer`) apaga `saving` solo en `complete` al guardar y `loading` solo en `complete` al cargar la oferta que se edita (`loadOffer`). La carga de categorías sí lo apaga también en `error`.
- `JobSeekerProfilePageComponent` (`features/profiles/pages/job-seeker-profile`) apaga `loading` solo en `complete` al cargar `GET /profiles/me`; el guardado sí apaga `saving` en `error`.
- Ambas plantillas muestran `error()` con `<app-error-state>` y `success()` en la parte superior de la página, encima del formulario. El botón de envío se deshabilita con `form.invalid || saving()`, así que hoy un campo inválido deshabilita el botón sin explicar por qué: ningún campo de estos dos formularios muestra mensaje propio.
- Patrón existente de error de campo: `<span class="field-error">` bajo el control, con `touched && invalid`, y la regla `.field-error` en el CSS de cada componente (`account-page`, `company-verification-page`, `register-page`, `login-page` y las de recuperación). `ApiFailure.details` y `ApiFailure.fieldMessage(field)` ya existen en `core/http/api-failure.ts`.
- El backend valida el rango salarial en `OfferService.validateSalaryRange` y responde `400 SALARY_RANGE_INVALID` sin `details`. Los nombres de campo de `details` coinciden con los de los formularios (`OfferRequest` y `SaveJobSeekerProfileRequest` tienen los mismos nombres que los controles).
- Ver proposal.md para la motivación y specs para el comportamiento.

## Goals / Non-Goals

**Goals:**
- Ninguna solicitud de estas dos pantallas deja un indicador encendido.
- Los errores se ven donde la persona está: bajo el campo o junto al botón.

**Non-Goals:**
- Migrar a `finalize()` el resto de pantallas (apagan sus indicadores también en `error`; se adaptan cuando otro change las toque).
- Un componente compartido de error de campo: se sigue el patrón `.field-error` local que ya usan siete pantallas.
- Mover «Tus ofertas» fuera de `publish-offer-page` (`add-my-offers-page`), ni tocar su acción de cierre, que ya maneja bien sus errores.
- Rotular estados en español (`localize-domain-labels`).

## Decisions

1. **`finalize()` en todas las suscripciones de las dos pantallas.** Las suscripciones de `publish-offer-page` (categorías, guardado, carga de la oferta, carga de «Tus ofertas») y de `job-seeker-profile-page` (carga y guardado) apagan su indicador con `.pipe(finalize(() => …set(false)))` y se quitan los `set(false)` de `complete` y `error`. Se cambian también las que ya funcionaban, porque el punto 12 pide corregir el patrón anterior en el código que se toca. La carga de «Tus ofertas» no tiene indicador propio y no cambia. *Alternativa descartada:* agregar `set(false)` en `error`; funciona, pero repite el patrón que el punto 12 reemplaza.

2. **Validador de rango salarial como validador de grupo.** Una función pura `salaryRangeValidator` en `features/offers/validators/salary-range.validator.ts`, con su `.spec.ts`, aplicada al `FormGroup` con la clave de error `salaryRange`. Compara solo cuando ambos campos tienen un número; trata `''`, `null` y `undefined` como vacío (el `input type="number"` entrega `null` al borrarlo aunque el control se inicialice con `''`). El mensaje se muestra bajo la fila de salarios cuando el grupo tiene `salaryRange` y alguno de los dos campos fue tocado o modificado. Como el botón ya depende de `form.invalid`, queda deshabilitado sin lógica adicional. *Alternativa descartada:* validar en `save()`; no daría el mensaje mientras se escribe y el botón seguiría habilitado.

3. **Errores del servidor por campo en un signal.** Cada pantalla tiene `fieldErrors = signal<Record<string, string>>({})` y un `formError = signal<string | null>(null)`. Al fallar el envío:
   - se toman los `details` cuyo `field` es un control del formulario y se guardan en `fieldErrors`;
   - en `publish-offer-page`, el `code` `SALARY_RANGE_INVALID` se guarda en `fieldErrors` bajo la clave `salaryRange`, que la plantilla muestra en el mismo lugar que el validador de la decisión 2;
   - todo lo demás (otros `code`, `details` de campos que no están en el formulario, fallos de red) va a `formError`; `VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB` además enciende `companyRequired`, como hoy.
   Un nuevo envío limpia `fieldErrors`, `formError`, `companyRequired` y el éxito. El error de un campo se borra cuando cambia su valor (una suscripción a `valueChanges` de cada control con error, con `takeUntilDestroyed`); el de `salaryRange`, cuando cambia cualquiera de los dos salarios. *Alternativa descartada:* `setErrors` sobre los controles con el error del servidor; se mezcla con los validadores propios y Angular lo borra en la siguiente validación de forma poco predecible.

4. **Plantilla: tres zonas.**
   - **Arriba:** solo los errores de carga de la pantalla (`loadError`: categorías, oferta que se edita, perfil propio, «Tus ofertas»), con `<app-error-state>`. Se separan de los del envío para que un fallo al guardar no termine arriba.
   - **Bajo cada campo:** `<span class="field-error" role="alert">` con el mensaje del validador propio (tocado e inválido) o, si no hay, el de `fieldErrors`.
   - **Encima del botón:** `formError` con `<app-error-state>`, el enlace «Verificar mi empresa» cuando `companyRequired()` y el mensaje de éxito (`<p class="success" role="status">`).
   Los textos de validación propia se escriben en español y siguen el tono de las pantallas de cuenta (por ejemplo «Escribe el cargo o título, hasta 120 caracteres.»).

5. **Estilos.** Se copia la regla `.field-error` de `account-page.component.css` al CSS de cada pantalla (mismo color y tamaño) y se agrega el espaciado de la zona del botón. Todo HTML y CSS tocado se formatea con Prettier.

## Cumplimiento

- **`docs/frontend_conventions.md`:** punto 11 (estado de carga y acciones deshabilitadas durante la solicitud, sin bloquear la pantalla), punto 12 (`finalize()` en todas las suscripciones tocadas, con una prueba de error por indicador) y punto 13 (errores de campo bajo el campo y error general junto al botón, con `role="alert"`). Se reutilizan `ApiFailure`, `app-error-state` y el patrón `.field-error`.
- **Contrato de la API:** se leen `code` y `details` de `ApiFailure`, que es donde el interceptor deja el sobre; no se agregan ni modifican endpoints.
- **Pruebas:** el validador nuevo tiene su `.spec.ts`; los specs de ambas pantallas cubren cada escenario de los specs del change.
- **Specs:** `job-offers` y `job-seeker-profiles`, solo requisitos agregados.
- **Formato:** Prettier sobre todo HTML y CSS tocado.
- No se define ni modifica ningún estándar.

## Risks / Trade-offs

- [La persona no entiende por qué el botón está deshabilitado si el campo inválido no fue tocado, por ejemplo al cargar una oferta antigua con rango inválido] → El mensaje del rango se muestra también si el grupo es inválido tras cargar la oferta en edición (los controles se marcan como tocados después de `patchValue`).
- [Un `details` con un nombre de campo que no existe en el formulario se perdería] → Va a `formError`, de modo que siempre se muestra algo.
- [Mover el éxito junto al botón lo aleja de «Tus ofertas», donde aparece la oferta nueva] → Es temporal: `add-my-offers-page` lleva la gestión de ofertas a su propia página.
