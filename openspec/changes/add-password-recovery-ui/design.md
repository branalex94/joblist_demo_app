# Design

## Context

Ver `proposal.md` (Why y Decisiones confirmadas). Estado observado:

- **Backend completo.** `POST /api/auth/recovery` (`PhoneRequest`) y `POST /api/auth/recovery/confirm` (`ConfirmPasswordRecoveryRequest`) responden `200` con `data` nulo (`AuthContractTest.recoveryStartAndConfirmAre200WithNullData`).
- **Límites del emisor** (`PhoneVerificationService`): espera de 60 s entre envíos, 3 envíos por ventana de 15 min, vigencia de 10 min y 5 intentos por código. `startPasswordRecovery` traga a propósito el `429` (`VERIFICATION_RESEND_WAIT` y `VERIFICATION_RESEND_LIMIT`) para no revelar nada: la solicitud siempre devuelve `200`, haya o no cuenta y se haya enviado o no el código.
- **Un solo error en confirmar.** Código incorrecto, vencido, agotado o teléfono sin cuenta devuelven `400 VERIFICATION_CODE_INVALID`.
- **Frontend.** `register-page` ya resuelve un flujo con código y reenvío (`AuthApiService.resendVerification`) como una página con dos fases. `login-page` termina en `returnUrl || '/account'` y `guestGuard` redirige a `/` a quien ya tiene sesión. `AuthApiService` aún no tiene métodos de recuperación.
- **Convención de estilos.** El proyecto usa hojas `.css` externas (no `.scss`) en todas las pantallas; se sigue lo existente, como pide `docs/frontend_conventions.md`.

## Goals / Non-Goals

**Goals:**
- Un recorrido completo olvidé-mi-contraseña → código → nueva contraseña → login, utilizable también con entrega manual del código.
- No filtrar si una cuenta existe (el comportamiento del backend se conserva de punta a punta).

**Non-Goals:**
- Cambiar el backend, el contrato o los límites de envío. El `429` seguirá tragado y la pantalla no puede avisar del tope de envíos.
- Distinguir «inválido» de «vencido»: el backend no lo permite y hacerlo facilitaría enumerar cuentas.
- Iniciar sesión automáticamente tras confirmar: la confirmación revoca todas las sesiones y el flujo termina en el login.
- Extraer validadores compartidos de teléfono o contraseña: implicaría refactorizar `login-page` y `register-page` fuera del alcance.

## Decisions

**1. Dos rutas con carga independiente.** `/recovery` y `/recovery/confirm`, cada una un componente en su carpeta con `.ts`, `.html` y `.css`, cargado perezosamente como el resto de `authRoutes`, ambos con `guestGuard`.
Alternativa descartada: una sola página con fases (patrón de `register-page`). Pierde el teléfono al recargar y obliga a pedir un código nuevo, con 60 s de espera, a quien recibió el código manualmente más tarde.

**2. El teléfono viaja por estado de navegación.** La solicitud navega con `router.navigate(['/recovery/confirm'], { state: { phone } })` y la confirmación lo lee de `router.getCurrentNavigation()?.extras.state` en el constructor, con `history.state` como respaldo. No se usa query param: quedaría en el historial, en los registros del servidor y en el referer. Angular guarda `state` en `history.state`, así que sobrevive a una recarga del navegador sin guardar nada en almacenamiento. Una entrada directa deja el campo vacío.

**3. La cuenta regresiva vive solo en el cliente.** Un `signal<number>` que descuenta cada segundo (con `setInterval` limpiado en `ngOnDestroy`). En la confirmación arranca en 60 si la persona llegó desde la solicitud y en 0 si entró directo, porque el cliente no puede saber cuándo se emitió el último código. Tras cada reenvío vuelve a 60. La cuenta regresiva reduce las repeticiones, pero no garantiza un envío: la interfaz nunca afirma que se envió algo.
Alternativa descartada: pedir al backend el tiempo restante; exigiría un endpoint nuevo y revelaría que existe un código reciente para ese teléfono.

**3.b Mensaje genérico idéntico.** El mismo texto en la solicitud y en el reenvío, redactado sin prometer envío ni éxito («Si el número está registrado, recibirás un código. Puede tardar unos minutos; si no llega, espera antes de intentarlo de nuevo»).

**4. Un mensaje de éxito sin parámetros en la URL.** Tras confirmar, `router.navigate(['/login'], { state: { passwordRecovered: true } })`; `login-page` lo lee igual que la decisión 2 y muestra el aviso con `role="status"`. Como `state` queda en `history.state`, el aviso reaparece en una recarga y en «atrás»; es aceptable y no contiene datos sensibles.

**5. Destino por defecto del login.** `login-page` cambia `'/account'` por `'/offers'` y mantiene `returnUrl` con prioridad. Cuando `add-public-and-user-dashboards` cree el landing, ese change mueve el valor a `/` (la dependencia se anota en `docs/orden-de-implementacion.md`). Aplica a todos los inicios de sesión, también al de un administrador, que no tiene hoy un panel propio al que llegar por defecto.

**5.b Una sola constante de destino.** `core/navigation/default-destination.ts` exporta `DEFAULT_DESTINATION = '/offers'` y la usan el login, `guestGuard`, `adminGuard` y la ruta `**`. Antes esos tres últimos enviaban a `/`, que muestra la guía de diseño: una persona con sesión (sin botón de cerrar sesión hasta `add-logout-ui`) quedaba atrapada sin poder abrir `/login`, `/register` ni `/recovery`. `''` queda como está; el #9 cambia la constante a `/` cuando exista el landing.

**6. Validaciones espejo del backend, sin extraerlas.** Teléfono `^\+?[1-9]\d{7,14}$`, código `^\d{6}$`, contraseña 12 a 72. Se repiten en cada formulario como ya hacen `login-page` y `register-page`. La confirmación de contraseña se valida con un validador de grupo y no se envía. Un error del servicio se lee con `ApiFailure` y su `message`; la pantalla decide por `code` (`VERIFICATION_CODE_INVALID`) y no por el estado HTTP.

**7. Errores de confirmar conservan lo escrito.** Ante `VERIFICATION_CODE_INVALID` se limpia solo el campo del código; teléfono y contraseña se mantienen, y se ofrece el reenvío.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| `api-contract` | No hay endpoints nuevos ni modificados. El frontend consume el sobre solo a través de `ApiHttpService` (`post<null, …>`) y de `ApiFailure`; decide por `code`. |
| `docs/frontend_conventions.md` | Carpeta, `.ts`, `.html` y `.css` externos por pantalla; reutiliza `app-button`, `app-error-state` y `app-loading-state`; estado de carga con texto contextual, campos y acciones deshabilitados, `aria-busy` y `role="status"`. |
| Reutilizar patrones | Formularios reactivos con `FormBuilder.nonNullable`, `ApiFailure`, y rutas perezosas con `guestGuard` como `register-page`. |
| Una prueba por archivo de lógica | Specs para el servicio, ambas páginas y `login-page`. |
| Privacidad / no enumeración | Mensaje genérico; sin teléfono en URL; el reenvío no promete envío. |

Ninguna desviación.

## Risks / Trade-offs

- **El límite de 3 envíos por 15 min se traga en silencio** → la persona puede esperar un código que no llegará. Mitigación: el mensaje genérico dice que puede tardar y que espere antes de reintentar; un backend que informe el límite revelaría información y queda fuera de alcance.
- **Entrada directa con cuenta regresiva en 0** → un reenvío inmediato puede toparse con la espera de 60 s del backend y no enviar nada. Mitigación: es inocuo; el siguiente intento tras 60 s funciona.
- **Estado de navegación perdido al abrir la pantalla en otra pestaña** → el teléfono llega vacío. Mitigación: es un campo editable.
- **Cambiar el destino del login altera un flujo existente** → los usuarios aterrizan en `/offers` en lugar de `/account`. Mitigación: queda explícito en el spec y en el orden de implementación; el landing real lo reajusta.
- **Los administradores aterrizan en `/offers`.** Sin panel propio, deben llegar a las rutas de administración por su enlace. Se acepta mientras no exista el layout global.
