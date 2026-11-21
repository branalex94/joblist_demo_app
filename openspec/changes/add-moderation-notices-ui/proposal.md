# Proposal

## Why

La sección 8H exige que el usuario conozca por qué se removió su publicación o se suspendió su cuenta. El backend guarda avisos (`ModerationNotice`) y los expone en `GET /api/notifications/mine`, pero el frontend no los muestra. Además, `readAt` existe pero no hay forma de marcar un aviso como leído.

## What Changes

- Agregar una sección "Avisos" para el usuario autenticado con la acción, el objetivo, el motivo y la fecha.
- Mostrar un indicador de avisos no leídos en la navegación.
- Agregar un endpoint para marcar avisos como leídos.
- Mostrar en «Mis ofertas» (`/my-offers`, de `add-my-offers-page`) el motivo de rechazo u ocultamiento junto a la oferta. Esa página ya muestra `reviewReason` como «Motivo: …» cuando existe; este change decide si basta o si se distingue la acción (rechazo, ocultamiento) y se enlaza con el aviso.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: marcar avisos como leídos y escenarios de interfaz.

## Impact

- Backend: `ModerationNoticeController` (PATCH de lectura), `ModerationNotice.markRead`.
- Frontend: `notifications-api.service.ts`, nueva página de avisos, indicador en el layout (`add-public-and-user-dashboards`).

## Configuración para producción

No requiere. Si más adelante se avisa también por SMS o WhatsApp, se reutilizaría el proveedor de mensajería.

## Dudas abiertas

1. Una cuenta suspendida no puede iniciar sesión y no verá el aviso de su suspensión. ¿Se muestra el motivo en la respuesta de login rechazado, o se avisa por SMS?
