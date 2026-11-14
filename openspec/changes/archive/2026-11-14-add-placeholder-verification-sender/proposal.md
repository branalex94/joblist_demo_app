# Proposal

## Why

La única implementación de `PhoneVerificationSender` es `LocalPhoneVerificationSender` (`@Profile("local")`), que escribe el código en el log a nivel DEBUG. Con `SPRING_PROFILES_ACTIVE=prod` el backend **no inicia** porque no hay ningún bean que envíe los códigos, y `docs/deploy-render.md` recomienda como parche usar el perfil `local` en Render (con rutas de claves y credenciales de base de datos pensadas para desarrollo).

El primer hito es un **MVP presentable y funcional como piloto cerrado en Puerto Asís**. El proveedor de SMS real se decidió posponer (ver `add-sms-verification-provider`), pero el piloto necesita ejecutarse con el perfil `prod` y sus secretos reales. Hace falta un sender provisional, explícito y seguro por defecto, que permita a un operador entregar los códigos a mano a un grupo pequeño y conocido de usuarios.

## Decisiones confirmadas

- Hito del MVP: piloto funcional y cerrado (registro, verificación de empresa, publicar, postularse, contacto por WhatsApp), con moderación manual.
- El SMS real queda fuera del MVP; este change es solo el puente.
- Los usuarios del piloto reciben el código de un operador con acceso a los logs.

## What Changes

- Agregar `LoggingPhoneVerificationSender`, que escribe el teléfono y el código en el log a nivel INFO con un prefijo fácil de buscar, para que el operador pueda localizarlo y entregarlo.
- Seleccionar el sender por propiedad y no por perfil: `app.verification.sender` con el valor `log` (placeholder). El valor `sms` queda reservado para `add-sms-verification-provider`.
- **Fallo cerrado:** con el perfil `prod`, si `app.verification.sender` no está definido el backend no inicia y explica cómo configurarlo. Nadie despliega el placeholder por accidente.
- Con `log` activo en `prod`, registrar una advertencia al arrancar: los códigos van al log y no hay entrega automática al usuario.
- Mantener sin cambios los límites actuales de reenvío, ventana y vigencia del código.
- Reemplazar `LocalPhoneVerificationSender` por el nuevo sender (o conservarlo solo como alias del perfil `local`), para tener una única implementación provisional.
- Actualizar `docs/deploy-render.md`: eliminar el parche del perfil `local` y documentar la variable y el procedimiento de entrega manual de códigos.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: la entrega del código de verificación de teléfono admite un canal provisional por log para el piloto, seleccionado de forma explícita, y el arranque en producción exige que ese canal esté configurado.

## Impact

- Backend: `auth/application` (nuevo sender y selección por propiedad), configuración de `prod`, validación al arrancar.
- Pruebas: arranque con y sin la propiedad, y contenido del log (sin otras credenciales).
- Documentación: `docs/deploy-render.md` y `docs/api.md` si describe la entrega de códigos.
- Sin dependencias externas ni costos.
- Relación: `add-sms-verification-provider` pasa a ser el seguimiento post-MVP que añade el valor `sms`. `add-password-recovery-ui`, `add-appeal-ui` y `add-admin-appeals-ui` quedan fuera del MVP hasta entonces.

## Configuración para producción

| Variable | Valor inicial | Uso |
|---|---|---|
| `APP_VERIFICATION_SENDER` | `log` | Canal de entrega de códigos (`log` provisional; `sms` cuando exista el proveedor) |

- El operador necesita acceso a los logs del backend (en Render, la pestaña *Logs*) para leer los códigos.
- Los códigos en el log son secretos de corta vida: limitar quién ve los logs y no reenviarlos a servicios externos de agregación.

## Pendientes

- Si el log lleva el teléfono completo o enmascarado. Se propone completo, porque el operador debe saber a quién entregarle el código.
- Procedimiento y tiempos de entrega manual del código frente a su vigencia (hoy 10 min) y al límite de reenvío (60 s).
