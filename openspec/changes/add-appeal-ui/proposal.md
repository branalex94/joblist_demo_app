# Proposal

## Why

La sección 8G permite apelar suspensiones de cuenta y publicaciones aportando evidencia. El backend acepta apelaciones (`POST /api/appeals`) para cuentas suspendidas y ofertas rechazadas u ocultas, pero no hay pantalla para enviarlas.

## What Changes

- Permitir apelar una oferta rechazada u oculta desde «Mis ofertas» (`/my-offers`), con explicación.
- Permitir apelar una suspensión de cuenta. La cuenta suspendida no puede iniciar sesión (sus sesiones se revocan), así que se necesita una vía de apelación sin sesión: una página pública que verifique la identidad mediante teléfono y código.
- Mostrar el estado de la apelación (abierta, aceptada, rechazada).

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `moderation`: apelación de suspensión sin sesión activa y escenarios de interfaz.
- `user-auth`: posible propósito de verificación nuevo (`APPEAL`) para validar identidad de una cuenta suspendida.

## Impact

- Frontend: `appeals-api.service.ts`, acción en `my-offers-page` («Mis ofertas», `/my-offers`), nueva página pública de apelación.
- Backend: endpoint público de apelación de suspensión con verificación por código; `VerificationPurpose`.

## Configuración para producción

- Si se adjunta evidencia como archivo: almacenamiento de objetos (ej. S3, Cloudflare R2, Cloudinary) con `STORAGE_BUCKET`, `STORAGE_ACCESS_KEY`, `STORAGE_SECRET_KEY`, `STORAGE_ENDPOINT`, más límite de tamaño y tipos permitidos.
- La verificación por código depende de un proveedor real de SMS (ver nota en el resumen: hoy solo existe el envío local).

## Dudas abiertas

1. ¿La evidencia es solo texto o también archivos (fotos, documentos)? Los archivos requieren almacenamiento externo y moderación de su contenido. Recomendación: solo texto en el MVP.
2. ¿Cómo apela alguien suspendido si no puede iniciar sesión? Opciones: página pública con código SMS (propuesta) o permitir login limitado solo para apelar.
