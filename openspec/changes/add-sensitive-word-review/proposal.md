# Proposal

## Why

La sección 8D exige revisar "publicaciones con palabras sensibles" y las de categoría "otros" con palabras sensibles. No existe ninguna detección de palabras sensibles.

## What Changes

- Agregar una lista de términos sensibles que los administradores pueden crear, editar y desactivar.
- Al crear o editar una oferta, buscar coincidencias en título, descripción y responsabilidades, sin distinguir mayúsculas ni tildes.
- Si hay coincidencia, la oferta queda en `PENDING_REVIEW` aunque otras reglas no lo exijan, y se registra qué términos coincidieron.
- Mostrar los términos coincidentes en la pantalla de revisión de ofertas.

## Capabilities

### New Capabilities

- `content-screening`: términos sensibles y detección automática al publicar.

### Modified Capabilities

- `job-offers`: la publicación pasa a revisión si contiene términos sensibles.
- `moderation`: la cola de revisión muestra el motivo automático.

## Impact

- Backend: nueva entidad de términos, servicio de detección, cambios en `OfferService.create/update`.
- Frontend: pantalla admin de términos y motivo en `admin-offers-page`.
- Interactúa con `limit-review-to-new-publishers`.

## Configuración para producción

- Cargar en la base de datos una lista inicial de términos (semilla) antes de abrir la plataforma.
- Sin claves externas.

## Dudas abiertas

1. ¿Quién define la lista inicial? Se necesita al menos un borrador (ej. "inversión inicial", "pago por inscripción", "multinivel", "contenido adulto").
2. ¿La lista se administra desde la UI o basta con un archivo de configuración? Recomendación: UI, para no tener que redesplegar.
3. ¿La categoría "otros" debe ir siempre a revisión o solo cuando hay coincidencia?
