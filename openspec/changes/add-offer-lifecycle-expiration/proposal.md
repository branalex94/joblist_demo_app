# Proposal

## Why

Hoy `INACTIVE` existe en `OfferStatus` pero ningún flujo lleva una oferta a ese estado, y suspender o desactivar al autor no toca sus ofertas: siguen visibles en la búsqueda pública y reciben postulaciones de una cuenta que ya no puede atenderlas. Tampoco existe ningún proceso programado en el backend, así que nada cierra las ofertas abandonadas. Una oferta de un autor inactivo debe dejar de mostrarse y, si el autor no vuelve, cerrarse sola.

> Depende de `add-offer-close-ui` (estado `CLOSED` de postulación y efecto del cierre sobre las postulaciones abiertas).

## Decisiones confirmadas

- Al suspender o desactivar al autor, sus ofertas `ACTIVE` pasan a `INACTIVE` y dejan de ser públicas.
- Si el autor vuelve a estar activo antes de 30 días, sus ofertas `INACTIVE` por esa causa se restauran a `ACTIVE`; pasado el plazo se cierran solas.
- Un ban permanente cierra sus ofertas de inmediato.
- El plazo de 30 días es configurable.
- Un ban permanente es una suspensión sin fecha de fin; una suspensión con fecha es temporal.
- Solo se tocan las ofertas `ACTIVE`: una oferta `HIDDEN` de un autor que se suspende conserva `HIDDEN` al restaurar.
- Una cuenta desactivada que se reactiva restaura sus ofertas igual que tras una suspensión, dentro del plazo.
- **Causa nueva de inactivación (de `add-company-verification-revocation`, archivado):** revocar la verificación de una empresa ya deja sus ofertas `JOB` activas en `INACTIVE`, con el motivo en `reviewReason` y sin registrar causa ni fecha. Este change debe incluir esas ofertas: la causa registrada distingue «autor suspendido o inactivo» de «verificación revocada». Al volver el autor a `ACTIVE` solo se restauran las de la primera causa. Las de la segunda se recuperan al reverificarse la empresa (que las guarda y pasan a `PENDING_REVIEW`, o se restauran solas si este change lo define) y se cierran pasado el plazo.

## What Changes

- Cuando la cuenta del autor pasa a suspendida o inactiva, sus ofertas `ACTIVE` pasan a `INACTIVE`, registrando desde cuándo.
- Cuando la cuenta vuelve a `ACTIVE` (fin de la suspensión o apelación aceptada), sus ofertas inactivadas por esa causa vuelven a `ACTIVE` si aún no se cerraron.
- Un job programado cierra (`CLOSED`) las ofertas que llevan más del plazo en `INACTIVE` y aplica el efecto de `add-offer-close-ui` sobre sus postulaciones abiertas.
- El ban permanente cierra las ofertas del autor al instante, con el mismo efecto sobre las postulaciones.
- Cada cierre o cambio hecho por el sistema queda en el historial de moderación con un actor de sistema, no con un id de cuenta.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-offers`: la oferta de un autor suspendido o inactivo deja de ser pública y se cierra tras el plazo.
- `moderation`: la suspensión, la desactivación y el ban de una cuenta tienen efecto sobre sus ofertas, y las acciones del sistema se registran.

## Estándares aplicables

- **Contrato de la API** (spec `api-contract`): no se agregan endpoints; las consultas públicas siguen devolviendo `ApiResponse<T>` con menos resultados.
- **Migraciones** (`docs/database-migrations.md`): una migración para registrar desde cuándo está inactiva una oferta y por qué causa.
- **Patrones de moderación existentes** (`ModerationAction`, actores de sistema como `SYSTEM_BOOTSTRAP`).
- Este change introduce el **primer proceso programado** del backend: lo documenta (configuración, idempotencia y despliegue con una sola instancia) en `docs/deploy-render.md` y en el diseño.

## Endpoints

- **Ninguno nuevo.** Cambia el efecto de las acciones de suspensión, desactivación y apelación de cuentas y de la búsqueda pública (`GET /api/offers`, `GET /api/offers/{id}`), que dejan de listar o devolver ofertas de autores suspendidos o inactivos. Cumplen el contrato de la API sin cambio de forma.

## Impact

- Backend: `ModerationService`, `AccountAdministrationService`, `JobOffer`, repositorio de ofertas, servicio de ciclo de vida de ofertas, job programado (`@EnableScheduling`) y migración.
- Frontend: etiqueta del estado `INACTIVE` en «Mis ofertas» (`/my-offers`) si no existe (los rótulos de estado viven en `core/offers/offer-labels.ts` hasta `localize-domain-labels`); sin pantallas nuevas.
- `docs/api.md`, `docs/deploy-render.md`, `docs/TODO.md` y `docs/orden-de-implementacion.md`.

## Configuración para producción

- Plazo antes del cierre automático (por defecto 30 días) y frecuencia del job; los nombres se fijan en el diseño.

## Fuera de alcance

- Vencimiento de ofertas `ACTIVE` por antigüedad y renovación por el autor.
- Notificaciones fuera de la aplicación.
- Ejecución distribuida del job con varias instancias.

## Pendientes

Ninguno que bloquee la implementación. `suspendAccount` ya admite una fecha de fin opcional, por lo que la suspensión sin fecha se interpreta como ban permanente sin cambiar su firma.
