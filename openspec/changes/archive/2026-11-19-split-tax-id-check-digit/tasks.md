## 1. Base de datos y backend

- [x] 1.1 Crear la migración `V4__split_tax_id_check_digit.sql`: agrega `check_digit varchar(1)`, rellena las filas existentes (quita puntos y espacios; separa tras el último guion o toma el último dígito), lo vuelve `NOT NULL` y deja `tax_id` solo con dígitos. Verificar con una prueba de migración contra PostgreSQL real (Testcontainers, al estilo de `RefreshTokenSessionStartMigrationTest`) que cubre `900123456-7`, `900.123.456-7` y un valor sin guion.
- [x] 1.2 Agregar `checkDigit` a `CompanyVerification` (columna, constructor, `resubmit` y getter) y a `CompanyVerificationResponse`. Verificar con `CompanyVerificationServiceTest` que `request` y el reenvío tras un rechazo guardan y devuelven número y DV.
- [x] 1.3 Cambiar `CompanyVerificationRequest`: `taxId` con `[0-9]{5,15}` y `checkDigit` con `[0-9]`, ambos obligatorios; actualizar `CompanyVerificationService` y `response`. Verificar con `CompanyVerificationContractTest`: `201` con `taxId` y `checkDigit` en `data`, `400 VALIDATION_FAILED` con `details` para `taxId` con separadores o fuera de rango y para `checkDigit` ausente o no numérico, `409 VERIFICATION_REQUEST_ACTIVE`, `403 VERIFIED_ACCOUNT_REQUIRED` y `401 UNAUTHENTICATED`.
- [x] 1.4 Alinear las pruebas que envían `taxId` (`CompanyVerificationServiceTest`, `ApplicationsContractTest`, `ErrorEndpointsContractTest`) y que la prueba de forma verifique `checkDigit` en el `GET`, en la cola `pending` y en el `PATCH`. Verificar con `./mvnw test -Dtest="CompanyVerification*,ApplicationsContractTest,ErrorEndpointsContractTest"`.
- [x] 1.5 Actualizar `docs/api.md` (fila de `/me/company-verification` y el cuerpo con `taxId` y `checkDigit`) y `scripts/e2e-api.ps1` (`taxId = "900$runId"` más `checkDigit = '7'`). Verificar con `ErrorCatalogDocTest` y revisando que el script envía ambos campos.

## 2. Frontend

- [x] 2.1 Actualizar los modelos `CompanyVerificationRequest` y `CompanyVerificationResponse` en `core/auth/auth-api.service.ts` con `checkDigit`, y crear una función pura que separa un valor pegado (`900.123.456-7`, `900123456-7`, `900123456`) en número y DV, y otra que formatea `número-dígito`. Verificar con sus specs (`ng test`).
- [x] 2.2 Cambiar `company-verification-page`: etiqueta «NIT o RUT», campo del número y campo corto del DV, separación al escribir o pegar, validadores (número de 5 a 15 dígitos, DV de un dígito), avisos por campo, precarga tras un rechazo y «NIT o RUT: 900123456-7» en el estado. Verificar con el spec de la página, que cubre pegar el valor completo, escribir por separado, valores inválidos, precarga y el cuerpo enviado.
- [x] 2.3 Cambiar `admin-company-verifications-page` para mostrar «NIT o RUT» como `número-dígito`. Verificar con su spec y con `admin-api.service.spec.ts` actualizados.

## 3. Verificación final

- [x] 3.1 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida) sin pruebas omitidas. Verificar con `./mvnw test`.
- [x] 3.2 Ejecutar la suite y la compilación del frontend. Verificar con `ng test --watch=false` y `ng build`.
- [x] 3.3 Comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`. Verificar con `EnvelopeCoverageTest` y `ApiResponseShapeContractTest`.
- [x] 3.4 Validar los artefactos. Verificar con `openspec validate split-tax-id-check-digit`.
