# Tasks

## 1. Configuración y migración

- [x] 1.1 Crear `V3__add_refresh_token_session_start.sql` (columna `session_started_at` con `DEFAULT now()`, relleno con `created_at` y `NOT NULL`) y agregar el campo a `RefreshToken`; verificar con `SchemaMigrationTest` (migración limpia y `ddl-auto=validate`) y con una prueba que compruebe que las filas previas toman `created_at`
- [x] 1.2 Crear las propiedades `security.session.privileged.*` (`idle-timeout`, `absolute-lifetime`, `access-token-ttl`) con sus valores por defecto y la validación de coherencia al arrancar, más una constante única de roles privilegiados; verificar con una prueba de configuración que cubra los valores por defecto y cada combinación incoherente (no positivo, inactividad <= token de acceso, tope < inactividad)
- [x] 1.3 Documentar las tres propiedades y sus variables de entorno en `application.properties` y `docs/deploy-render.md`; verificar que cada variable nombrada en el documento coincide con la del código

## 2. Sesión privilegiada en el backend

- [x] 2.1 `JwtService`: vigencia del token de acceso según los roles (5 min para `ADMIN`/`MODERATOR`, 1 h para el resto); verificar con `JwtServiceTest` (privilegiado, no privilegiado, sin roles)
- [x] 2.2 `TokenSessionService`: `issue` fija `session_started_at` (ahora en el login, el del token anterior al rotar) y la vigencia de la credencial renovable `min(ahora + inactividad, inicio + tope)` para cuentas privilegiadas; verificar con `TokenSessionServiceTest` para los escenarios «Sesión activa se mantiene», «El tope no se reinicia al renovar» y «La credencial renovable no excede el tope»
- [x] 2.3 `TokenSessionService.refresh`: decidir con los roles que la cuenta tiene al renovar (ya se lee una sola vez) y rechazar con `INVALID_REFRESH_TOKEN`, sin revocar las demás sesiones, cuando una cuenta privilegiada supera la inactividad o el tope, incluida la cuenta ascendida con una credencial de usuario común; las cuentas no privilegiadas no cambian; verificar con `TokenSessionServiceTest` (reloj fijo) para «Inactividad máxima superada», «Tope absoluto superado», «Cuenta ascendida…», «Cuentas no privilegiadas sin cambios» y «Sesiones anteriores al cambio»
- [x] 2.3.1 Actualizar `TokenSessionServiceTest`, `AccountAuthServiceTest` y `BootstrapAdminScriptTest` al nuevo constructor de `RefreshToken` y de `TokenSessionService`; verificar con la ejecución de esas tres clases en verde
- [x] 2.4 Prueba de contrato de `POST /api/auth/refresh`: éxito `200` con los seis campos del sobre y el par de tokens, `401 INVALID_REFRESH_TOKEN` (inactividad, tope, revocada, desconocida) y `400 VALIDATION_FAILED` con `details` para `refreshToken`, sin `status`, `statusCode` ni `error`; verificar con `AuthContractTest`
- [x] 2.5 Documentar en `docs/api.md` la duración de la sesión según el rol y los motivos por los que `POST /api/auth/refresh` responde `401 INVALID_REFRESH_TOKEN`; verificar con `ErrorCatalogDocTest` (sin constantes nuevas) y la revisión de la sección de autenticación

## 3. Roles desde la cuenta en rutas administrativas

- [x] 3.1 `JwtAuthFilter`: en `/api/admin/**` leer la cuenta con `findWithRolesById` y construir las autoridades con sus roles actuales, y conservar los del token en las demás rutas; verificar con una prueba del filtro para «Rol retirado», «Rol otorgado» y «Cuenta sin rol administrativo», y comprobar que las demás rutas no cambian
- [x] 3.2 Prueba de contrato de las rutas administrativas con los errores del sobre: `401 UNAUTHENTICATED` (sin token, vencido, cuenta no activa) y `403 ACCESS_DENIED` (sin rol o rol retirado con token vigente), con `data` nulo y los seis campos; verificar con `WebSecurityConfigTest` y `AdminAccountControllerTest`
- [x] 3.3 Prueba de integración contra PostgreSQL real (Testcontainers) que inicie sesión como `ADMIN`, retire el rol en la base y compruebe el `403` en la siguiente petición con el mismo token de acceso; verificar con esa prueba en verde

## 4. Sesión vencida en el frontend

- [x] 4.1 `SessionService`: señal `sessionExpired` que se activa cuando una renovación con credencial guardada recibe `401` (en la renovación y en `restore()`) y se consume al leerla, sin activarse si no había credencial; verificar con `session.service.spec.ts` para «Vence durante el uso», «Restauración al recargar» y «Visitante sin sesión»
- [x] 4.2 `authInterceptor`: al fallar la renovación con sesión vencida, navegar a `/login` con `returnUrl` igual a la ruta actual y propagar el error, sin navegar desde las rutas de autenticación; verificar con `auth.interceptor.spec.ts` (incluido que no hay bucle en `/login`)
- [x] 4.3 `LoginPageComponent`: mostrar el mensaje de sesión vencida con `role="status"` solo cuando se consume la señal y mantener el uso de `returnUrl` para el reingreso; verificar con `login-page.component.spec.ts` para «Reingreso» y «Visita normal al inicio de sesión»
- [x] 4.4 Alinear `scripts/e2e-api.ps1` si el recorrido de sesión o de administración asume la vigencia del token de acceso; verificar con la ejecución del script contra el backend en Compose o dejar constancia de que no lo afecta

## 5. Verificación final

- [x] 5.1 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida) y la del frontend (`ng test` y `ng build`) sin pruebas omitidas, y comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`; verificar con los comandos de cada suite en verde
- [ ] 5.2 Recorrer en Compose, con la inactividad configurada en un valor corto (por ejemplo `PT1M`), un inicio de sesión como `ADMIN`, la renovación con actividad, el vencimiento por inactividad con redirección al inicio de sesión y el reingreso a la ruta de origen; verificar con el recorrido y dejarlo anotado en el commit o en el change

## Workflow follow-up

- Archivar el change y sincronizar `user-auth`.
- Marcar `harden-admin-sessions` ✅ en `docs/orden-de-implementacion.md` (estado actual, Ola 1 y diagrama), y actualizar la línea «Siguiente» a la Ola 2 (`add-admin-company-verification-ui`).
- Corregir en esa tabla que `add-logout-ui` ya está archivado.
