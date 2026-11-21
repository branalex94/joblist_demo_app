# Proposal

## Why

Al editar una oferta con un salario mínimo mayor que el máximo, el backend responde `400 SALARY_RANGE_INVALID` y el botón «Guardar cambios» se queda en «Guardando…» deshabilitado para siempre: la pantalla apaga su indicador solo en `complete`, que RxJS no emite cuando la solicitud falla. Además, el error aparece en la parte superior de un formulario largo, lejos del botón, y es fácil no verlo. Hoy la persona no puede corregir y reenviar su oferta sin recargar la página, lo que bloquea el flujo principal del piloto (hito A).

Una revisión de todas las suscripciones del frontend encontró el mismo fallo en otros dos puntos: la carga de la oferta que se edita y la carga del perfil laboral dejan la pantalla en «Cargando…» si fallan.

## Decisiones confirmadas

- **Indicadores con `finalize()`:** todo indicador de carga o envío de las pantallas que toca este change se apaga con `finalize()` (punto 12 de `docs/frontend_conventions.md`).
- **El rango salarial se valida en el formulario:** un mínimo mayor que el máximo se marca antes de enviar y la oferta no se envía. Si el backend igualmente responde `SALARY_RANGE_INVALID`, el mensaje se muestra en los campos de salario.
- **Ubicación de los errores (punto 13, opciones a + b):** el error de un campo se muestra debajo de ese campo (validaciones propias, `details` de un `400 VALIDATION_FAILED` y los `code` que corresponden a un campo); el error general del envío y el mensaje de éxito se muestran junto al botón de envío. Los errores de carga de la pantalla siguen arriba, porque no pertenecen a un envío.
- **Alcance:** `publish-offer-page` (publicar y editar) y `job-seeker-profile-page` (perfil laboral). El resto de pantallas ya apagan sus indicadores en `error` y se adaptarán al punto 12 cuando otro change las toque.
- **Va antes de `add-my-offers-page`:** ese change mueve «Tus ofertas» fuera de `publish-offer-page`; este deja el formulario corregido primero.

## What Changes

- `publish-offer-page`: tras cualquier error al publicar o editar, el botón vuelve a quedar disponible; si falla la carga de la oferta que se edita, desaparece «Cargando formulario…» y se muestra el error.
- `publish-offer-page`: validación del rango salarial en el formulario, con el mensaje bajo los campos de salario y el botón deshabilitado mientras el rango sea inválido.
- `publish-offer-page`: errores de campo bajo cada campo (incluidos los `details` del backend y `SALARY_RANGE_INVALID`); el error general, el aviso para verificar la empresa y el mensaje de éxito, junto al botón de envío.
- `job-seeker-profile-page`: si falla la carga del perfil, la pantalla no queda bloqueada; los errores de campo del guardado se muestran bajo cada campo y el error general y el éxito, junto al botón.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: el formulario de publicación valida el rango salarial antes de enviar, permite reintentar tras un error y muestra los errores junto al campo o al botón de envío.
- `job-seeker-profiles`: la pantalla «Perfil laboral» no queda bloqueada si falla la carga y muestra los errores del guardado junto al campo o al botón de envío.

## Estándares aplicables

- **Convenciones de frontend** (`docs/frontend_conventions.md`): puntos 11 (estados de carga), 12 (`finalize()`) y 13 (ubicación de errores), reutilización del estilo `.field-error` ya usado en las pantallas de autenticación y de `ApiFailure.fieldMessage()`.
- **Contrato de la API** (spec `api-contract`): el frontend usa `code` y `details` del sobre tal como llegan; no se agregan ni modifican endpoints.
- **Formato HTML/CSS/SCSS** (Prettier, `openspec/config.yaml`).
- Este change no define ni modifica ningún estándar: aplica los puntos 12 y 13, ya documentados.

## Endpoints

- **Ninguno nuevo ni modificado.** Se consumen `POST /offers`, `PATCH /offers/{id}`, `GET /offers/mine`, `GET /profiles/me` y `PUT /profiles/me` sin cambios. `scripts/e2e-api.ps1` y `docs/api.md` no cambian.

## Impact

- Frontend: `features/offers/pages/publish-offer` y `features/profiles/pages/job-seeker-profile` (componente, plantilla, estilos y specs).
- Backend: ninguno.
- `docs/orden-de-implementacion.md`: registrar este change en la Ola 2 (hito A), antes de `add-my-offers-page`.

## Configuración para producción

No requiere.
