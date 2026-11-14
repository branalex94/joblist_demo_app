# Proposal

## Why

La única implementación de `PhoneVerificationSender` es `LocalPhoneVerificationSender` (`@Profile("local")`), que escribe el código en los logs. Con `SPRING_PROFILES_ACTIVE=prod` el backend **no inicia** porque no hay ningún bean que envíe los códigos (documentado en `docs/deploy-render.md`). Sin SMS no hay registro, verificación de teléfono ni recuperación de contraseña en producción.

## What Changes

- Implementar un `PhoneVerificationSender` de producción contra un proveedor de SMS, activo fuera del perfil `local`.
- Mensaje corto en español con el código y su vigencia, sin enlaces (reduce el riesgo de phishing y el filtrado del operador).
- Manejo de errores del proveedor: reintento limitado, registro sin exponer el código y respuesta genérica al usuario.
- Mantener los límites actuales (reenvío cada 60 s, ventana de 15 min, TTL de 10 min) y agregar un tope diario por número y por IP para controlar costo y abuso.
- Fallar al arrancar en `prod` con un mensaje claro si faltan las credenciales del proveedor.
- Diseñar la interfaz para permitir otro canal más adelante (ej. WhatsApp Business) sin cambiar los servicios.

## Capabilities

### New Capabilities

- `sms-delivery`: envío de códigos de verificación por SMS en producción y sus límites.

### Modified Capabilities

- `user-auth`: límites diarios de envío de códigos.

## Impact

- Backend: nueva clase en `auth/application` (o `notifications`), configuración por perfil, `PhoneVerificationService` (tope diario), cliente HTTP del proveedor.
- Documentación: actualizar `docs/deploy-render.md`, que hoy recomienda usar `local` temporalmente.
- Costos: cada SMS tiene costo; conviene estimarlo según el volumen esperado de registros.

## Configuración para producción

| Variable | Ejemplo | Uso |
|---|---|---|
| `SMS_PROVIDER` | `twilio` | Proveedor activo |
| `SMS_ACCOUNT_ID` | `ACxxxxxxxx` | Identificador de la cuenta del proveedor |
| `SMS_AUTH_TOKEN` | (secreto) | Credencial del proveedor |
| `SMS_SENDER` | `+1XXXXXXXXXX` o ID alfanumérico | Remitente |
| `SMS_DAILY_LIMIT_PER_PHONE` | `5` | Tope diario por número |
| `SMS_DAILY_LIMIT_PER_IP` | `20` | Tope diario por IP |

## Pendientes

- Ver `docs/TODO.md`: elección de proveedor (Twilio, AWS SNS, Infobip o un proveedor colombiano como Hablame o Masivapp, que suelen ser más baratos y entregan mejor a operadores locales) y quién asume el costo. En el modelo multi-tenant, ¿cada entidad paga sus SMS?
