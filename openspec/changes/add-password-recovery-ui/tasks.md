# Tasks

## 1. Servicio de recuperación

- [x] 1.1 Agregar `startRecovery(phone)` y `confirmRecovery({ phone, code, newPassword })` a `core/auth/auth-api.service.ts`, ambos con `ApiHttpService.post<null, …>` a `/auth/recovery` y `/auth/recovery/confirm`; verificar con `ng test --include=**/auth-api.service.spec.ts` que cada uno envía el cuerpo esperado y trata la respuesta `200` con `data` nulo como una acción sin resultado.
- [x] 1.2 Cubrir en `auth-api.service.spec.ts` el error `400 VERIFICATION_CODE_INVALID` (llega como `ApiFailure` con ese `code`); verificar con el mismo comando.

## 2. Página de solicitud (`/recovery`)

- [x] 2.1 Crear `features/auth/pages/recovery-request/` con `.ts`, `.html` y `.css`: formulario de teléfono con el patrón `^\+?[1-9]\d{7,14}$`, `app-button`, `app-error-state`, `app-loading-state`, campos y acción deshabilitados con `aria-busy` mientras la solicitud está en curso; verificar con `ng build` sin errores de importación.
- [x] 2.2 Al responder `200`, mostrar el mensaje genérico (con `role="status"`) sin afirmar que se envió un código, y ofrecer continuar a `/recovery/confirm` con `navigate(..., { state: { phone } })`; agregar el enlace «Ya tengo un código» que navega sin enviar nada; verificar con `ng test --include=**/recovery-request-page.component.spec.ts`.
- [x] 2.3 Escribir el spec de la página (`recovery-request-page.component.spec.ts`): teléfono inválido no llama al servicio, el mensaje es idéntico para cualquier respuesta `200`, el estado de carga deshabilita el formulario, un error del servicio se muestra sin bloquear, y «Ya tengo un código» no emite ninguna petición; verificar con el mismo comando.

## 3. Página de confirmación (`/recovery/confirm`)

- [x] 3.1 Crear `features/auth/pages/recovery-confirm/` con `.ts`, `.html` y `.css`: formulario de teléfono (editable), código `^\d{6}$`, nueva contraseña de 12 a 72 caracteres y su confirmación con un validador de grupo; el teléfono se lee de `getCurrentNavigation()?.extras.state` o de `history.state` y queda vacío en una entrada directa; verificar con `ng build`.
- [x] 3.2 Implementar el envío: con `200` navegar a `/login` con `state: { passwordRecovered: true }`; con `VERIFICATION_CODE_INVALID` mostrar el mensaje del servicio, limpiar solo el código, conservar teléfono y contraseña y ofrecer pedir otro código; cualquier otro error se muestra sin bloquear; verificar con `ng test --include=**/recovery-confirm-page.component.spec.ts`.
- [x] 3.3 Implementar el reenvío con cuenta regresiva de 60 s (`signal` y `setInterval` limpiado en `ngOnDestroy`): inicia en 60 si se llegó desde la solicitud y en 0 en una entrada directa, vuelve a 60 tras cada reenvío, usa el teléfono del formulario y muestra el mismo mensaje genérico; verificar con el mismo spec usando `fakeAsync` y `tick`.
- [x] 3.4 Completar el spec (`recovery-confirm-page.component.spec.ts`): teléfono precargado y editable, entrada directa con teléfono vacío, validación de cada campo sin llamar al servicio, confirmación distinta no se envía, éxito navega al login con el estado, código inválido conserva lo escrito, y el estado de carga deshabilita los campos; verificar con el mismo comando.

## 4. Rutas e inicio de sesión

- [x] 4.1 Registrar `recovery` y `recovery/confirm` en `auth.routes.ts` con `loadComponent`, `canActivate: [guestGuard]` y títulos; verificar con una prueba de rutas (o el spec de las páginas) que un visitante con sesión es redirigido y uno sin sesión accede.
- [x] 4.2 En `login-page`: agregar el enlace «¿Olvidaste tu contraseña?» a `/recovery`; leer `passwordRecovered` del estado de navegación y mostrar el aviso de éxito con `role="status"` solo en esa llegada, que indique que la contraseña cambió y que se cerraron las sesiones en todos los dispositivos; verificar con `ng test --include=**/login-page.component.spec.ts`.
- [x] 4.3 En `login-page`: cambiar el destino por defecto de `/account` a `/offers`, conservando `returnUrl` con prioridad; verificar en `login-page.component.spec.ts` los casos sin `returnUrl` (navega a `/offers`) y con `returnUrl` (navega a esa ruta).

- [x] 4.4 Crear la constante compartida `DEFAULT_DESTINATION` (`/offers`) en `core/navigation/default-destination.ts` y usarla en `login-page`, `guestGuard`, `adminGuard` y en la ruta `**` de `app.routes.ts` (que hoy redirigen a `/`, la guía de diseño); verificar con `rg "createUrlTree\(\['/'\]\)|redirectTo: ''" frontend/src` sin coincidencias fuera de pruebas.
- [x] 4.5 Actualizar las pruebas de `guestGuard`, `adminGuard`, `auth.routes.spec.ts` y la ruta inexistente para esperar `/offers`; verificar con `ng test --include=**/admin.guard.spec.ts --include=**/auth.guards.spec.ts --include=**/auth.routes.spec.ts`.

## 5. Documentación

- [x] 5.1 Actualizar `docs/ops-admin-recovery.md` (paso 4 del primer administrador): reemplazar la nota «hasta que `add-password-recovery-ui` esté desplegada…» por el uso de «¿Olvidaste tu contraseña?», y mencionar que quien ya tiene el código puede entrar directo a `/recovery/confirm`; verificar releyendo que el procedimiento no cite endpoints como vía principal.
- [x] 5.2 En `docs/orden-de-implementacion.md`: marcar el #1 como hecho al terminar y anotar en el #9 (`add-public-and-user-dashboards`) que debe mover el destino por defecto del login de `/offers` a `/`; verificar que ambas anotaciones aparecen y que el diagrama de olas sigue coherente.

## 6. Verificación

- [x] 6.1 Ejecutar la suite completa del frontend (`ng test` sin pruebas omitidas) y `ng build`, y verificar que ambos terminan sin errores.
- [x] 6.2 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida) y comprobar que el change no la alteró y que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`.
- [ ] 6.3 Recorrer el flujo completo en Docker Compose con el canal provisional: pedir el código desde `/recovery`, leer `VERIFICATION_CODE` en el log, confirmar en `/recovery/confirm` (también por entrada directa), iniciar sesión con la nueva contraseña y comprobar que aterriza en `/offers`; verificar que una cuenta sin registrar muestra el mismo mensaje y que las sesiones previas quedan revocadas.

## Workflow follow-up

- Archivar el change tras la revisión, con `/opsx:archive add-password-recovery-ui`, para que `user-auth` incorpore los requisitos nuevos.
