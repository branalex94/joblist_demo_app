# Tasks

## 1. Canal provisional y selección por propiedad

- [x] 1.1 Crear `LoggingPhoneVerificationSender` en `auth/application`: escribe a nivel INFO una línea `VERIFICATION_CODE phone=<teléfono> code=<código>` y nada más. Verificar con `LoggingPhoneVerificationSenderTest` (captura del log) que la línea contiene el prefijo, el teléfono y el código, que está en nivel INFO y que no incluye otros datos.
- [x] 1.2 Crear la configuración que expone el único `PhoneVerificationSender` según `app.verification.sender` (`log` devuelve el sender provisional; ausente o desconocido lanza `IllegalStateException` con el nombre `APP_VERIFICATION_SENDER` y los valores admitidos). Verificar con `VerificationSenderConfigurationTest` los casos: `log`, propiedad ausente, valor desconocido y `sms` aún no soportado.
- [x] 1.3 Emitir la advertencia de arranque cuando el canal es `log` y el perfil activo no es `local` (y ninguna en `local`). Verificar en la misma prueba de configuración con ambos perfiles, y con `ApplicationContextRunner` que un perfil no `local` sin la propiedad no inicia y con `log` sí.
- [x] 1.4 Eliminar `LocalPhoneVerificationSender`; en `application-local.properties` agregar `app.verification.sender=log` y quitar la línea del logger DEBUG. Verificar con `grep` que no quedan referencias a `LocalPhoneVerificationSender` en `backend/`.
- [x] 1.5 Hacer que `SchemaMigrationTest` (perfil `test`, no `local`) declare `app.verification.sender=log` y use el sender real, eliminando su `NoSmsConfig`: un bean de prueba con el mismo nombre choca con la fábrica. Verificar que toda la suite del backend pasa (`./mvnw test` en `backend/`).
- [x] 1.6 Registrar en `docs/api.md` ("Códigos de verificación en local") el nombre de la propiedad, el nivel INFO y la cadena `VERIFICATION_CODE` a buscar. Verificar que el comando de `docker compose logs backend | Select-String ...` documentado devuelve el código al registrar una cuenta local.

## 2. Despliegue y procedimiento del operador

- [x] 2.1 Actualizar `docs/deploy-render.md`: agregar `APP_VERIFICATION_SENDER=log` a la tabla de variables de `prod`, eliminar el parche del perfil `local` (paso 4, paso 7 y la sección "Verificación de registro antes de integrar SMS") y aclarar que ya no se requiere un proveedor SMS para iniciar. Verificar que el documento no contiene instrucciones de usar `local` en Render.
- [x] 2.2 Documentar en `docs/deploy-render.md` el procedimiento de entrega manual: dónde ver los logs, cómo buscar `VERIFICATION_CODE`, cómo cruzar el teléfono, plazos (vigencia de 10 min, 60 s entre reenvíos, 3 por 15 min), cómo ajustar `security.verification.code-ttl` y las condiciones del piloto cerrado (acceso restringido a logs). Verificar que otra persona puede seguirlo de principio a fin sin información adicional.
- [x] 2.3 Dejar nota en `docs/TODO.md` (o donde se registre) de que el canal `log` es provisional y se retira con `add-sms-verification-provider`. Verificar que la nota enlaza ambos changes.

## 3. Verificación integrada

- [ ] 3.1 Con un perfil distinto de `local` y sin `APP_VERIFICATION_SENDER`, iniciar el backend y verificar que falla con el mensaje que nombra la variable y los valores admitidos.
- [ ] 3.2 Con `APP_VERIFICATION_SENDER=log` y el mismo perfil, iniciar el backend contra PostgreSQL, verificar la advertencia de arranque, registrar una cuenta, encontrar la línea `VERIFICATION_CODE` en el log y completar `POST /auth/verify-phone` con ese código.
- [ ] 3.3 Ejecutar `openspec validate add-placeholder-verification-sender --strict` y la suite completa del backend; verificar que ambas pasan.
