# Proposal

## Why

RF-008 y el flujo principal ("se cierra la publicación si se reporta como completada") exigen que el autor cierre su oferta. El backend lo soporta (`POST /api/offers/{id}/close`, solo ofertas `ACTIVE`), pero no hay botón en el frontend. Además, al cerrarse una oferta sus postulaciones abiertas quedan en `SUBMITTED` o `IN_REVIEW` para siempre: el postulante sigue viendo una solicitud "en curso" sobre una vacante que ya no existe y la empresa conserva solicitudes que ya no puede atender.

## Decisiones confirmadas

- Al cerrarse una oferta, sus postulaciones `SUBMITTED` e `IN_REVIEW` pasan a un estado nuevo `CLOSED` («Oferta cerrada»). Las `ACCEPTED`, `REJECTED` y `WITHDRAWN` no cambian: ya tienen un resultado.
- El efecto se aplica en **todos** los caminos que cierran una oferta: el cierre del autor (`POST /offers/{id}/close`) y la acción `CLOSE` de moderación. El cierre automático de `add-offer-lifecycle-expiration` reutiliza el mismo efecto.
- El «aviso» al postulante es el estado visible en «Mis postulaciones»; no se crea un aviso de moderación (`ModerationNotice`), que es para sanciones.
- Una oferta `INACTIVE` sigue sin poder cerrarse a mano: hoy ningún flujo la deja en ese estado y su cierre pasa a `add-offer-lifecycle-expiration`.
- La empresa puede seguir consultando el contacto de una postulación `CLOSED`: `GET /applications/{applicationId}/contact` no cambia.

## What Changes

- Agregar la acción "Cerrar oferta (vacante cubierta)" en "mis ofertas" para ofertas activas, con confirmación integrada en la página.
- Mostrar el estado `CLOSED` de la oferta como "Vacante cerrada".
- Nuevo valor `CLOSED` en `ApplicationStatus`: lo asigna el sistema, no la empresa. La empresa no puede fijarlo ni salir de él con `PATCH /applications/{id}/status`.
- Al cerrar una oferta, pasar a `CLOSED` sus postulaciones abiertas en la misma transacción que el cierre.
- "Mis postulaciones" y la lista de postulaciones de la empresa muestran `CLOSED` como "Oferta cerrada".

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: escenarios de interfaz para el cierre y efecto del cierre sobre las postulaciones abiertas.
- `job-applications`: nuevo estado `CLOSED`, quién lo asigna y que no admite transiciones manuales.

## Estándares aplicables

- **Contrato de la API** (spec `api-contract` y `openspec/config.yaml`): ningún endpoint cambia de forma; el valor nuevo del estado es texto cerrado.
- **Convenciones de frontend** (`docs/frontend_conventions.md`) y estado de carga/errores de las operaciones asíncronas.
- **Migraciones** (`docs/database-migrations.md`): se amplía la restricción de enum de `job_applications.status`.
- **Formato HTML/CSS/SCSS** (Prettier, `openspec/config.yaml`).
- Este change no define ni modifica ningún estándar.

## Endpoints

- **Sin cambio de forma, con efecto nuevo:** `POST /api/offers/{offerId}/close` y la acción `CLOSE` de moderación de ofertas cierran también las postulaciones abiertas; siguen devolviendo `ApiResponse<OfferResponse>`.
- **Valor nuevo en la respuesta:** `GET /api/applications/mine` y `GET /api/offers/{offerId}/applications` pueden devolver `status` `CLOSED`.
- **Rechazo por reglas de transición existentes:** `PATCH /api/applications/{applicationId}/status` con `CLOSED` como destino, o sobre una postulación ya `CLOSED`, responde `409` `APPLICATION_STATUS_INVALID`; no se agrega ningún código de error.
- **Contrato del cierre:** `POST /api/offers/{offerId}/close` queda cubierto con sus errores por contrato (`401`, `404`, `409`, `400`).
- Todos cumplen el contrato de la API (errores y respuestas).

## Impact

- Backend: `ApplicationStatus`, `JobApplication` (cierre por sistema), `JobOffer`/servicio de ofertas y de moderación (cascade en cada cierre), repositorio de postulaciones (actualización por oferta), migración `V7`.
- Frontend: `offers-api.service.ts` (`close`), `publish-offer-page` (sección mis ofertas), `applications-api.service.ts` (estado `CLOSED`), `my-applications-page` y `employer-applications-page` (etiqueta del estado).
- `docs/api.md` (estado nuevo y rechazos), `scripts/e2e-api.ps1`, `docs/TODO.md` y `docs/orden-de-implementacion.md`.

## Configuración para producción

No requiere.

## Fuera de alcance

- Cerrar ofertas `INACTIVE`, el cierre automático por tiempo y el cierre al suspender o desactivar al autor: `add-offer-lifecycle-expiration`.
- Notificar al postulante fuera de la aplicación (SMS o WhatsApp).
- Reabrir una oferta cerrada o restaurar sus postulaciones.

## Pendientes

Ninguno que bloquee la implementación.
