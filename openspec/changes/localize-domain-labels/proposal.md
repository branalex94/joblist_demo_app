# Proposal

## Why

La plataforma está en español, pero varias pantallas muestran valores de dominio tal como los envía la API, en inglés y en MAYÚSCULAS. En `/admin/users` cada cuenta se ve como «+573001234567 · USER, EMPLOYER» y «ACTIVE · teléfono verificado»; en `/admin/reports` aparecen «OFFER #12 · FRAUD», y en «Tus ofertas» de `/publish-offer` el estado de la oferta sale crudo (`PENDING_REVIEW`, `ACTIVE`…). Quien modera o publica no debería leer identificadores técnicos. Hoy solo las pantallas de postulaciones traducen sus estados, cada una con un `statusLabel` propio, sin un patrón común.

## What Changes

- Mostrar en español, en la interfaz, los valores cerrados que hoy salen crudos:
  - **Roles de cuenta:** `USER`, `EMPLOYER`, `MODERATOR`, `ADMIN` (por ejemplo «Usuario», «Empresa», «Moderador», «Administrador»).
  - **Estado de cuenta:** `ACTIVE`, `SUSPENDED`, `INACTIVE` (por ejemplo «Activa», «Suspendida», «Inactiva»).
  - **Reportes (administración):** tipo de objetivo `OFFER` y `USER`, y categoría `FRAUD`, `SPAM`, `MISLEADING`, `ABUSIVE`, `ILLEGAL`, `PRIVACY`, `OTHER`.
  - **Estado de la oferta propia** en «Tus ofertas» (o «Mis ofertas», `/my-offers`, si `add-my-offers-page` ya está archivado), en la sección «Mis ofertas» del dashboard de usuario y en el mensaje de éxito al publicar o editar (hoy dice, por ejemplo, «La oferta quedó en estado active»): `PENDING_REVIEW`, `ACTIVE`, `INACTIVE`, `REJECTED`, `WITHDRAWN`, `HIDDEN`, `CLOSED`. Textos sugeridos: «En revisión», «Publicada», «Inactiva», «Rechazada», «Retirada», «Oculta por moderación».
  - **`CLOSED` según el tipo de oferta:** «Vacante cerrada» solo para las ofertas `JOB`; las `SERVICE` muestran «Cerrada», porque un servicio no es una vacante. Hoy todas muestran «Vacante cerrada», así que la función del estado de oferta recibe también el tipo.
- Centralizar las traducciones en un único módulo del frontend (por ejemplo `core/i18n/labels.ts`) con una función por enumeración, y reemplazar los `statusLabel` locales de las pantallas de postulaciones por ese módulo, para que no haya dos formas de hacerlo.
- Un valor desconocido (un enum nuevo que el frontend aún no conoce) se muestra tal cual y nunca rompe la pantalla.
- **No cambia la API.** Los valores siguen viajando como identificadores estables en inglés (el contrato exige que los estados y tipos cerrados sean texto estable y que el frontend decida por `code` y por valor); solo cambia lo que ve la persona.

## Capabilities

### New Capabilities

- `ui-localization`: los textos de interfaz que representan valores cerrados del dominio se muestran en español, con una única fuente de traducciones y un comportamiento definido para valores desconocidos.

### Modified Capabilities

- `job-offers`: el requisito «Cierre de oferta desde la interfaz» fija hoy que el estado `CLOSED` se muestra como «Vacante cerrada»; pasa a distinguir el tipo (`JOB` «Vacante cerrada», `SERVICE` «Cerrada»).

## Impact

### Estándares

- **Aplican:** contrato de la API (`api-contract`: los estados y tipos cerrados son texto estable, no se traducen en la API), `docs/frontend_conventions.md` y los patrones de la interfaz (componentes standalone, specs por archivo).
- **Define:** una convención nueva, «los valores cerrados se traducen en el frontend desde un único módulo de etiquetas». Se documenta como requisito en el spec `ui-localization` y en `docs/frontend_conventions.md`.

### Endpoints

- Ninguno nuevo ni modificado: no afecta a `docs/api.md` ni a `scripts/e2e-api.ps1`, y cumple el contrato de la API sin cambios en los cuerpos.

### Código

- **Frontend:** nuevo `core/i18n/labels.ts` con sus specs; `admin-users-page`, `admin-reports-page`, `publish-offer-page` y las dos pantallas de postulaciones (`my-applications`, `employer-applications`) pasan a usarlo. También la sección «Mis ofertas» del dashboard (`features/home/home-labels.ts`, que hoy repite `offerStatusLabel`) y, si `add-my-offers-page` ya está archivado, su módulo `core/offers/offer-labels.ts`, que se mueve a `core/i18n/labels.ts` en lugar de convivir con él.
- **Backend:** ninguno.

## Decisiones pendientes

- **Alcance de la primera entrega.** Mínimo pedido: roles y estado de cuenta en `/admin/users`. Propuesto: incluir también reportes y el estado de oferta propia, porque tienen el mismo problema. Falta confirmarlo.
- **Textos exactos** de cada traducción (por ejemplo «Empresa» o «Empleador» para `EMPLOYER`; «No seleccionada» ya existe para postulaciones y se conserva). Decidido: `CLOSED` se distingue por tipo de oferta («Vacante cerrada» en `JOB`, «Cerrada» en `SERVICE`).
- **Roles múltiples:** cómo mostrar una cuenta con varios roles (lista separada por coma, o solo el de mayor jerarquía). `USER` va siempre; conviene decidir si se oculta cuando hay otro rol.
- **Formato de fechas y otros textos** en inglés que pudieran aparecer en administración: se revisan al diseñar, no se asumen aquí.
- **Orden:** sin dependencias duras. Conviene después de `add-admin-company-verification-ui`, que ya toca las cabeceras administrativas, y antes de cualquier pantalla nueva que muestre estados.
