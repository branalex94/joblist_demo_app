# Proposal

## Why

La sección 6 exige verificar la existencia de la empresa. Los usuarios pueden solicitar la verificación (nombre de empresa y NIT) y el backend expone `GET /api/admin/company-verifications/pending` y `PATCH /api/admin/company-verifications/{id}`, pero no hay pantalla administrativa. Por eso ninguna empresa puede ser aprobada desde la interfaz, nunca se otorga el rol `EMPLOYER` y el contacto de postulantes nunca se habilita: el flujo principal queda bloqueado. Es el primer change de la Ola 2 y bloquea a `clarify-publisher-eligibility`.

## What Changes

- Agregar la página `admin/company-verifications` con las solicitudes pendientes, de la más antigua a la más reciente: empresa, NIT, nombre del solicitante y fecha de solicitud.
- Aprobar o rechazar cada solicitud. Regla de negocio: el motivo es **opcional al aprobar** (aprobar significa que los datos de la empresa fueron verificados; la trazabilidad la dan `reviewedBy` y `reviewedAt`) y **obligatorio al rechazar** (el solicitante lo ve como `reviewReason` y sabe qué corregir). La pantalla valida el motivo al rechazar antes de enviar; el backend ya lo exige.
- Agregar `requesterName` a la respuesta de verificación de empresa, porque hoy solo trae `accountId` y el moderador no puede saber quién solicita. **No se expone el teléfono del solicitante** ni otro dato de contacto, para proteger la información de contacto de la empresa.
- Agregar el enlace «Verificación de empresas» en el encabezado de las cuatro páginas administrativas existentes (ofertas, reportes, usuarios, categorías) y en la nueva. No se extrae un componente de navegación compartido (queda para otro change).
- Dar un punto de entrada a la sección administrativa: hoy ninguna página fuera de `/admin/*` enlaza a ella y el login lleva a todos a `/offers`, así que las pantallas administrativas solo se alcanzan escribiendo la URL. Se agrega un enlace «Moderación» a `/admin/offers` en la cabecera de `/offers` y en la página de cuenta, visible solo para cuentas con rol `ADMIN` o `MODERATOR` (leído de `GET /api/me`). El destino del login no cambia.
- La pantalla muestra el NIT como texto. La validación del NIT por el moderador es manual (consulta en el RUES) en el MVP; no se adjuntan archivos.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: escenarios de interfaz para la revisión de verificación de empresa (listar pendientes, aprobar sin motivo, rechazar con motivo, rechazo sin motivo) y el campo `requesterName` en la solicitud de verificación.

## Impact

### Estándares

- **Aplican:** contrato de la API (spec `api-contract`), `docs/frontend_conventions.md` y el patrón de las páginas administrativas existentes (`admin-offers-page`: componente standalone con archivos TS, HTML y CSS externos, señales `loading`/`message`/`reason`, lectura vía `ApiHttpService.getAllPages`).
- **No define ni modifica** ningún estándar.

### Endpoints

- `GET /api/admin/company-verifications/pending`: sin cambio de ruta ni de orden (`submittedAt` ascendente, `id` de desempate). Su `data` incluye ahora `requesterName`.
- `PATCH /api/admin/company-verifications/{verificationId}`: sin cambio de comportamiento; responde `200` con la solicitud actualizada (incluye `requesterName`).
- `GET` y `POST /api/me/company-verification`: comparten el DTO, así que también devuelven `requesterName` (un recurso tiene un único DTO).
- Todos cumplen el contrato de la API (sobre `ApiResponse<T>`, errores con `code` estable: `VERIFICATION_REQUEST_NOT_FOUND` 404, `VERIFICATION_REQUEST_NOT_PENDING` 409, 400 `REJECTION_REASON_REQUIRED` si falta el motivo al rechazar).

### Código

- **Backend:** `CompanyVerificationResponse` y su mapeo en `CompanyVerificationService` (`requesterName`); pruebas de contrato correspondientes.
- **Frontend:** `AdminApiService` (métodos de listar y revisar verificaciones), modelo `CompanyVerificationResponse` en `auth-api.service.ts` (`requesterName`), nueva página en `features/admin/pages/company-verifications`, `admin.routes.ts`, los cuatro encabezados existentes y el nuevo enlace «Moderación» (componente compartido en `shared/ui`, usado en las páginas `offers` y `account`), con sus specs.
- **`docs/api.md`:** el campo `requesterName` en la forma de la solicitud.
- **`scripts/e2e-api.ps1`:** el recorrido de verificación de empresa ya existe; solo se alinea con el campo nuevo si lo verifica.

## Pendientes

- Ver `docs/TODO.md`: cómo valida el moderador el NIT. Para el piloto, consulta manual en el RUES; adjuntar RUT o cámara de comercio requeriría almacenamiento de archivos y queda fuera.
- Comerciantes sin NIT y efecto de revocar una verificación: los resuelve `clarify-publisher-eligibility`.
