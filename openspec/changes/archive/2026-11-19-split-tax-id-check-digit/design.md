## Context

Ver `proposal.md` (Why). Hoy `CompanyVerificationRequest` recibe `taxId` como un texto libre (`[A-Za-z0-9.-]{5,30}`), la entidad lo guarda en `tax_id varchar(30)` y el frontend lo muestra tal cual. Las rutas que devuelven la solicitud son cuatro y comparten `CompanyVerificationResponse`, así que el cambio de forma se hace una sola vez.

El esquema lo gestiona Flyway (`V1__baseline`, `V2`, `V3`). Aunque no hay datos reales, las bases de desarrollo ya aplicaron `V1`, y editarla rompería su checksum.

## Goals / Non-Goals

**Goals:**
- Guardar y exponer el número y el dígito de verificación (DV) por separado.
- Que pegar `900.123.456-7` en el formulario funcione sin errores.

**Non-Goals:**
- Calcular o validar el DV con el algoritmo de la DIAN.
- Distinguir NIT de RUT: ambos usan los mismos campos y no se guarda el tipo.
- Cambiar quién revisa o cómo (la consulta sigue siendo manual en el RUES).

## Decisions

**1. Nombres: se conserva `taxId` y se agrega `checkDigit`.**
`taxId` pasa a ser solo el número y `checkDigit` el DV. Alternativa: renombrar a `taxNumber`. Se descarta porque rompe más archivos (modelos, pruebas, script e2e, documentos) sin aportar claridad; la semántica nueva queda en el spec.

**2. Validación estricta en el servidor, tolerante en el cliente.**
El DTO exige `taxId` con `[0-9]{5,15}` y `checkDigit` con `[0-9]`, ambos `@NotBlank`. Se rechazan puntos, guiones y espacios. La tolerancia vive en el formulario, que separa el valor pegado. Así el contrato de la API es único y no hay normalización duplicada. Alternativa: que el servidor acepte `900123456-7` y lo parta; se descarta porque deja dos formas válidas del mismo dato. El rango de 5 a 15 dígitos cubre NIT de 9 dígitos y cédulas de RUT de persona natural.

**3. Migración Flyway `V4`, no editar la baseline.**
`V4` agrega `check_digit varchar(1)`, rellena las filas existentes, lo vuelve `NOT NULL` y limpia `tax_id`. El relleno es de mejor esfuerzo: quita puntos y espacios, y si el valor tiene la forma `dígitos-dígito` separa lo que va tras el último guion; si no, toma el último dígito como DV. Se acepta porque no hay datos reales y las filas de desarrollo son desechables; ninguna fila queda sin DV.

**4. Separación en el formulario.**
Un manejador de entrada en el campo del número quita puntos, espacios y guiones; si el valor tiene la forma `…-d`, mueve `d` al campo del DV. La función es pura y se prueba aparte. El DV es un `input` corto con `maxlength` 1 y `inputmode` numérico.

**5. Presentación `número-dígito`.**
Un único formateador en el frontend (`taxId + '-' + checkDigit`) se usa en la página de la empresa y en la del moderador. No se agregan puntos de miles.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API (`api-contract`) | Las cuatro rutas siguen devolviendo `ApiResponse<CompanyVerificationResponse>` o página; solo cambia la forma del recurso. El `POST` mantiene `201` y la colección sigue paginada con el orden `submittedAt` e `id`. |
| Un recurso, un DTO | `CompanyVerificationResponse` agrega `checkDigit` y lo comparten el `201`, el `200` del `GET` y el `PATCH`. |
| Errores | `VALIDATION_FAILED` con `details` `{ field, code, msg }` para `taxId` y `checkDigit`; `UNAUTHENTICATED`, `VERIFIED_ACCOUNT_REQUIRED` y `VERIFICATION_REQUEST_ACTIVE` ya existen. **No se crean `ErrorCode` nuevos.** |
| Catálogo y `docs/api.md` | Se actualiza la fila de `/me/company-verification` y el ejemplo de cuerpo. |
| Frontend (`docs/frontend_conventions.md`) | La pantalla sigue standalone con TS, HTML y CSS externos; los modelos de `core/auth` se alinean en este change. |
| Base de datos | Cambio de esquema solo por migración Flyway versionada. |
| Pruebas | Cada archivo de lógica tocado tiene su prueba; la validación del DTO se verifica con una prueba de contrato. |

## Endpoints modificados

Ninguno es nuevo. Todos devuelven `ApiResponse<T>` y ninguno tiene consulta con parámetros opcionales, así que no aplica la prueba contra PostgreSQL por parámetros nulos (la migración sí se prueba contra PostgreSQL real, ver tareas).

| Ruta | Cambio | Errores |
|---|---|---|
| `POST /me/company-verification` | Cuerpo con `taxId` y `checkDigit`; respuesta con ambos | `400 VALIDATION_FAILED`, `401 UNAUTHENTICATED`, `403 VERIFIED_ACCOUNT_REQUIRED`, `409 VERIFICATION_REQUEST_ACTIVE` |
| `GET /me/company-verification` | Respuesta con `checkDigit` | `401`, `404 VERIFICATION_REQUEST_NOT_FOUND` |
| `GET /admin/company-verifications/pending` | Cada elemento con `checkDigit`; orden por defecto `submittedAt` ascendente más `id`; sort válido `submittedAt` o `id`; consulta paginada en la base | `401`, `403 ACCESS_DENIED`, `400 INVALID_PARAMETER` |
| `PATCH /admin/company-verifications/{id}` | Respuesta con `checkDigit` | `401`, `403`, `404`, `409 VERIFICATION_REQUEST_NOT_PENDING`, `400 REJECTION_REASON_REQUIRED` |

Frontend: `core/auth/auth-api.service.ts` (modelos), `company-verification-page` y `admin-company-verifications-page`, sus specs, y `scripts/e2e-api.ps1`.

## Risks / Trade-offs

- [El relleno de `V4` puede inventar un DV en una fila con formato atípico] → Solo afecta bases de desarrollo, sin datos reales; se documenta y la prueba de migración cubre los formatos conocidos.
- [Sin validar el DV, un moderador puede aprobar un identificador con DV erróneo] → La revisión manual en el RUES lo detecta; el cálculo del DV queda como mejora aparte.
- [La separación en el cliente puede sorprender si la persona escribe un guion a mano] → El campo del DV recibe el valor y el foco, y los avisos de validación son por campo.

## Migration Plan

1. Desplegar el backend con `V4`; Flyway la aplica al arrancar.
2. Desplegar el frontend con el formulario nuevo. Como el contrato cambia, ambos se despliegan juntos.
3. Rollback: revertir el código; `V4` no se deshace sola (agrega una columna `NOT NULL`), por lo que en producción se revisaría antes de aplicarla. Hoy no hay producción.

## Open Questions

- ¿Se calcula el DV con el algoritmo de la DIAN para avisar de un error de digitación? Se puede decidir después sin cambiar los specs ni las tareas de este change.
