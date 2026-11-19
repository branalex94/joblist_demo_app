# Tasks

## 1. Backend: solicitante en la respuesta

- [x] 1.1 Agregar `requesterName` a `CompanyVerificationResponse` y llenarlo con el nombre de la cuenta en `CompanyVerificationService.response`; verificar con `CompanyVerificationServiceTest` (el nombre coincide con la cuenta y el DTO no tiene teléfono).
- [x] 1.2 Anotar `findAllByStatus` con `@EntityGraph(attributePaths = "account")` para no consultar la cuenta por fila; verificar con una prueba que lista varias pendientes y confirma el nombre de cada solicitante.
- [x] 1.3 Ampliar `CompanyVerificationContractTest`: `GET` de pendientes con sobre completo, página, `requesterName` y sin teléfono; `201` y `GET` de `/me/company-verification` con los mismos campos; `401 UNAUTHENTICATED`, `403 ACCESS_DENIED`, `400 INVALID_PARAMETER` por `sort` inválido, y en el `PATCH` `404 VERIFICATION_REQUEST_NOT_FOUND`, `409 VERIFICATION_REQUEST_NOT_PENDING` y `400 REJECTION_REASON_REQUIRED`; verificar con `.\mvnw.cmd -Dtest=CompanyVerificationContractTest test` desde `backend`.
- [x] 1.4 Documentar `requesterName` en `docs/api.md` (forma de la solicitud en `/me/company-verification` y en las rutas admin) y comprobar que `scripts/e2e-api.ps1` sigue pasando en el paso de verificación de empresa; verificar con `ErrorCatalogDocTest` sin cambios y leyendo la fila actualizada.

## 2. Frontend: modelo y servicio

- [x] 2.1 Agregar `requesterName: string` a `CompanyVerificationResponse` (`auth-api.service.ts`) y actualizar los fixtures de los specs que lo usan (`company-verification-page.component.spec.ts` y los demás que fallen al compilar); verificar con `ng test` de esos specs.
- [x] 2.2 Agregar a `AdminApiService` `pendingCompanyVerifications()` (`getAllPages` sobre `/admin/company-verifications/pending`) y `reviewCompanyVerification(id, approved, reason?)` (`PATCH`, sin `reason` cuando está vacío); verificar con casos nuevos en `admin-api.service.spec.ts` (URL, método y cuerpo con y sin motivo).

## 3. Frontend: página de revisión

- [x] 3.1 Crear `features/admin/pages/company-verifications` (TS, HTML y CSS externos, standalone) con listado de empresa, NIT, solicitante y fecha sin teléfono, estado vacío «No hay solicitudes de verificación pendientes.», carga y errores, siguiendo el patrón de `admin-offers-page`; verificar con `admin-company-verifications-page.component.spec.ts` (listado y estado vacío).
- [x] 3.2 Implementar aprobar y rechazar con motivo por solicitud (mapa de señal por `id`): aprobar con o sin motivo recortado; rechazar con motivo vacío no envía y pide el motivo; `reviewingId` evita un segundo envío; la tarjeta se retira usando la respuesta; verificar con un caso del mismo spec por escenario.
- [x] 3.3 Manejar `ApiFailure.code`: `VERIFICATION_REQUEST_NOT_PENDING` y `VERIFICATION_REQUEST_NOT_FOUND` retiran la tarjeta y avisan; cualquier otro error conserva la lista y permite reintentar; verificar con casos del spec que simulan cada respuesta.

## 4. Ruta y navegación

- [x] 4.1 Registrar `admin/company-verifications` en `admin.routes.ts` con `adminGuard` y título «Verificación de empresas»; verificar con `ng build` y con `auth.guards.spec` en verde.
- [x] 4.2 Agregar el enlace «Verificación de empresas» al encabezado de las páginas `offers`, `reports`, `users`, `categories` y a la nueva; verificar con un caso por página que el enlace existe y apunta a `/admin/company-verifications`.
- [x] 4.3 Extraer la lista de roles administrativos de `auth.guards.ts` a una constante compartida y crear `app-admin-link` en `shared/ui/admin-link` (enlace «Moderación» a `/admin/offers`, visible solo con sesión y rol `ADMIN` o `MODERATOR` según `GET /me`); verificar con `admin-link.component.spec.ts`: visible para `ADMIN` y para `MODERATOR`; oculto para `USER` y `EMPLOYER`, sin sesión (sin llamar a `/me`) y si `/me` falla.
- [x] 4.4 Colocar `app-admin-link` en las cabeceras de `/offers` y `/account`; verificar con casos en `offers-page.component.spec.ts` y `account-page.component.spec.ts` (el enlace aparece para un administrador y no para un usuario) y con `ng test` completo en verde.

## 5. Verificación integral

- [x] 5.1 Ejecutar la suite completa del backend (incluida `EnvelopeCoverageTest`) y comprobar que ningún controlador devuelve algo distinto de `ApiResponse`; verificar con `.\mvnw.cmd test` en verde y sin pruebas omitidas.
- [x] 5.2 Ejecutar `ng test` y `ng build` del frontend sin pruebas omitidas; verificar con ambos comandos en verde.
- [ ] 5.3 Recorrer el flujo en Compose: una empresa solicita, un administrador entra por el enlace «Moderación» y abre `/admin/company-verifications`, aprueba una sin motivo y rechaza otra con motivo, y el solicitante ve su estado; verificar que la aprobada obtiene el rol `EMPLOYER` y que `scripts/e2e-api.ps1` termina sin fallos.

## Workflow follow-up

- Archivar el change tras la revisión y sincronizar `user-auth`.
- Marcar el change como ✅ en `docs/orden-de-implementacion.md` (Ola 2, #4).
