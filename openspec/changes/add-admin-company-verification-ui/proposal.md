# Proposal

## Why

La sección 6 exige verificar la existencia de la empresa. Los usuarios pueden solicitar la verificación (nombre de empresa y NIT), y el backend expone `GET /api/admin/company-verifications/pending` y `PATCH /{id}`, pero no hay pantalla administrativa. Por eso ninguna empresa puede ser aprobada desde la UI, nunca se otorga el rol `EMPLOYER` y el contacto de postulantes nunca se habilita: el flujo principal queda bloqueado.

## What Changes

- Agregar la página `admin/company-verifications` con las solicitudes pendientes: empresa, NIT, solicitante y fecha.
- Aprobar o rechazar con motivo obligatorio al rechazar.
- Agregar el enlace en la navegación administrativa.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: escenarios de interfaz para la revisión de verificación de empresa.

## Impact

- Frontend: `admin-api.service.ts`, nueva página en `features/admin/pages`, `admin.routes.ts`.
- Backend: ninguno.

## Configuración para producción

- **Cuenta administradora inicial:** hoy no existe un mecanismo para crear el primer `ADMIN`. Decisión: script SQL, con recuperación de acceso bien planteada. Se propone tratarlo en un change propio (ver `docs/TODO.md`). Sin esto, ninguna pantalla administrativa es usable en producción.

## Pendientes

- Ver `docs/TODO.md`: cómo valida el moderador el NIT (consulta manual en el RUES o adjuntar RUT/cámara de comercio, que requeriría almacenamiento de archivos).
