# Proposal

## Why

La cuenta `ADMIN` tiene acceso completo a la plataforma: usuarios, información sensible, verificación de empresas, categorías y moderación. Hoy se protege solo con teléfono y contraseña, y la recuperación de contraseña llega por un código al teléfono. Eso deja dos riesgos:

- quien controle el número (por ejemplo, con un SIM swap) o lea el log del canal provisional puede fijar la contraseña del administrador y entrar;
- si el único administrador cae en manos equivocadas, nada más lo detiene.

Un segundo factor independiente del teléfono reduce ese riesgo. Un OTP por SMS no sirve: con el canal provisional cada ingreso necesitaría al operador, y el SMS no protege del SIM swap. Se usa una app autenticadora (TOTP).

## Decisiones confirmadas

- **TOTP** (contraseña de un solo uso basada en tiempo, RFC 6238), no OTP por SMS.
- Se exige **solo a `ADMIN`**. `MODERATOR` no lo necesita: su rol es de moderación (casos, reportes, ofertas, apelaciones).
- Es **obligatorio antes de abrir la plataforma al público**. Durante el piloto cerrado puede estar desactivado, por lo que se controla por configuración.
- El reinicio del segundo factor lo hace solo el operador, con el script de `bootstrap-platform-admin`.

## What Changes

- **Inscripción:** un administrador sin TOTP, cuando el MFA está exigido, solo puede completar la inscripción: ve el secreto y el código QR (`otpauth://`), confirma un primer código válido y recibe **códigos de respaldo de un solo uso**, que se muestran una única vez.
- **Inicio de sesión en dos pasos:** para un `ADMIN` con TOTP inscrito, las credenciales correctas no emiten sesión; emiten un desafío de corta vida que solo sirve para presentar el código TOTP (o un código de respaldo). Con el código correcto se emite la sesión.
- **Recuperación de contraseña:** fija la contraseña pero **no reinicia el TOTP** ni inicia sesión.
- **Protecciones:** el secreto se guarda cifrado; un mismo código no puede usarse dos veces; hay un límite de intentos con bloqueo temporal; los códigos de respaldo se guardan como hash y se consumen al usarse.
- **Registro:** los eventos de MFA (inscripción, inicio con código, uso de código de respaldo, intentos fallidos) se registran para auditoría.
- **Reinicio por el operador:** se agrega al script de `bootstrap-platform-admin` el modo *reiniciar MFA* para quien perdió el dispositivo y los códigos de respaldo.
- **Frontend:** pantalla de inscripción (QR, verificación, códigos de respaldo) y paso de código en el inicio de sesión.

## Capabilities

### New Capabilities

- `admin-mfa`: segundo factor TOTP para administradores: inscripción, desafío al iniciar sesión, códigos de respaldo, límites y reinicio por el operador.

### Modified Capabilities

- `user-auth`: el inicio de sesión de un `ADMIN` exige el segundo factor cuando el MFA está habilitado, y la recuperación de contraseña no reinicia ese factor.

## Impact

- Backend: nuevo paquete de MFA (servicio TOTP, almacenamiento cifrado del secreto, códigos de respaldo), `AccountAuthService.login` (desafío), `AuthController` (endpoints de inscripción y verificación), migración Flyway (`V2+`) con la tabla del segundo factor.
- Frontend: pantallas de inscripción y de código en `features/auth`, y manejo del desafío en el servicio de sesión.
- Operación: modo *reiniciar MFA* en `ops/sql/bootstrap-admin.sql` y su documento `docs/ops-admin-recovery.md`.
- Depende de `bootstrap-platform-admin` (script y primer administrador) y de `add-password-recovery-ui` (primer ingreso). Se apoya en `harden-admin-sessions` para el desafío de corta vida y las sesiones cortas.
- Se coordina con `support-per-entity-deployment`: el nombre del emisor del código QR sale de la marca de cada entidad y cada entidad tiene su propia clave de cifrado.

## Configuración para producción

| Propiedad (variable) | Valor inicial | Uso |
|---|---|---|
| `security.admin-mfa.required` (`SECURITY_ADMIN_MFA_REQUIRED`) | `false` en el piloto; `true` antes de abrir al público | Exige el segundo factor a los `ADMIN` |
| `security.admin-mfa.encryption-key` (`SECURITY_ADMIN_MFA_ENCRYPTION_KEY`) | (secreto) | Clave con la que se cifra el secreto TOTP; una por entidad, fuera del repositorio |
| `security.admin-mfa.issuer` (`SECURITY_ADMIN_MFA_ISSUER`) | nombre visible de la bolsa de trabajo | Emisor que muestra la app autenticadora |

## Pendientes

- Qué ocurre con los administradores existentes cuando se activa `required`: propuesta, inscripción obligatoria en el siguiente inicio de sesión.
- Cantidad de códigos de respaldo (propuesta: 10) y tolerancia de desfase de reloj (propuesta: un paso de 30 s).
- Si la ventana entre la recuperación de contraseña inicial y la inscripción del TOTP se cierra con el operador presente o con un secreto entregado en el script.
- Si acciones sensibles (suspender cuentas, cambiar roles) deben pedir el código de nuevo.
