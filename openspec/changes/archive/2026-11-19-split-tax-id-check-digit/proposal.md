# Proposal

## Why

La verificación de empresa guarda el NIT en un único texto libre (`taxId`, patrón `[A-Za-z0-9.-]{5,30}`). Los comerciantes sin NIT usan su RUT, que cumple el mismo papel. En Colombia el NIT y el RUT se escriben con un dígito de verificación (DV) separado por guion; un campo único invita a errores de formato y a rechazos innecesarios. Separar el número del DV evita esa fricción.

## Decisiones confirmadas

- El NIT o el RUT se aceptan de igual manera como identificador tributario.
- Al registrarlo, el número y el DV van en campos separados.
- No hay datos reales; se despliega desde cero, así que no se necesita migración de datos real. El esquema cambia con una migración Flyway nueva (`V4`), porque las bases de desarrollo ya aplicaron la baseline.

## What Changes

- El formulario de verificación pide el número y el DV por separado, con la etiqueta "NIT o RUT". Si la persona pega `900.123.456-7`, la interfaz separa el DV sola.
- **BREAKING (contrato):** `taxId` pasa a ser solo el número (5 a 15 dígitos, sin separadores) y se agrega `checkDigit` (un dígito) en la solicitud y en la respuesta.
- El DTO `CompanyVerificationRequest`, la entidad `CompanyVerification` y la base de datos (`V4`) guardan número y DV por separado.
- La pantalla del moderador y la respuesta de la API muestran ambos datos como `número-dígito`.
- Actualizar `docs/api.md` y `scripts/e2e-api.ps1`.

### Endpoints que cambian

Cumplen el contrato de la API (sobre `ApiResponse`, errores con `code` estable); no se crean `ErrorCode` nuevos.

| Ruta | Cambio |
|---|---|
| `POST /me/company-verification` | El cuerpo y la respuesta `201` llevan `taxId` y `checkDigit`; un valor inválido responde `400 VALIDATION_FAILED` con `details` por campo |
| `GET /me/company-verification` | La respuesta lleva `checkDigit` |
| `GET /admin/company-verifications/pending` | Cada elemento lleva `checkDigit` |
| `PATCH /admin/company-verifications/{id}` | La respuesta lleva `checkDigit` |

## Estándares

- **Aplican:** contrato de la API (spec `api-contract`), `docs/frontend_conventions.md`, un único DTO por recurso, cambios de esquema solo por migración Flyway.
- **No define ni modifica ninguno.** Solo cambia el contenido del recurso de verificación.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: requisitos de la solicitud de verificación de empresa (identificador con DV, captura en la interfaz, forma de la respuesta y revisión por el moderador).

## Impact

- Backend: `CompanyVerificationRequest`, `CompanyVerificationResponse`, `CompanyVerification`, `CompanyVerificationService`, migración `V4`.
- Frontend: `core/auth/auth-api.service.ts` (modelos), `company-verification-page`, `admin-company-verifications-page` y sus specs.
- `scripts/e2e-api.ps1` y `docs/api.md`: se alinean en este change.
- Pruebas del backend que envían `taxId` (`CompanyVerificationContractTest`, `CompanyVerificationServiceTest`, `ApplicationsContractTest`, `ErrorEndpointsContractTest`).
- Backend y frontend se despliegan juntos, porque el contrato cambia.

## Pendientes

- ¿Se calcula y valida el DV con el algoritmo de la DIAN, o se confía en la consulta manual del moderador en el RUES? Recomendación: validación de formato en el MVP; el cálculo del DV es una mejora posterior.
