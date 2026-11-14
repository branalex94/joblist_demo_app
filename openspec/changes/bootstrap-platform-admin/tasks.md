# Tasks

## 1. Protección del acceso administrativo

- [ ] 1.1 Extraer de `SchemaMigrationTest` la base compartida de pruebas de integración (contenedor PostgreSQL 16, claves JWT efímeras y `app.verification.sender=log`) para reutilizarla en las pruebas nuevas. Verificar que `SchemaMigrationTest` sigue pasando con `./mvnw test -Dtest=SchemaMigrationTest` en `backend/`.
- [ ] 1.2 Agregar a `UserAccountRepository` una consulta de cuentas `ADMIN` con estado `ACTIVE`, ordenadas por id y con bloqueo pesimista de escritura. Verificar con `AdminAccountQueryTest` (integración, PostgreSQL real) que devuelve solo administradores activos, excluye suspendidos y no administradores, y que PostgreSQL acepta el bloqueo con ese `JOIN`.
- [ ] 1.3 Aplicar en `ModerationService.suspendAccount` las reglas del diseño (actor con roles leídos de la base de datos; 403 si un no administrador suspende a un administrador; 409 si el destino es el único administrador activo; sin cambios para destinos no administradores). Verificar en `ModerationServiceTest`: moderador contra administrador (403, sin cambios ni sesiones revocadas), administrador contra administrador con otro activo (se aplica), único administrador (409), destino no administrador (igual que antes) y actor inexistente.
- [ ] 1.4 Probar la carrera de suspensiones simultáneas: dos administradores, únicos activos, se suspenden a la vez desde dos hilos. Verificar en una prueba de integración que exactamente una suspensión se aplica y que queda un administrador activo.
- [ ] 1.5 Hacer que `ReportService.applyRepeatOffenderRule` no suspenda cuentas con rol `ADMIN` (los reportes se conservan). Verificar en `ReportServiceTest` que un administrador que cumple la condición de reincidencia no es suspendido y que una cuenta común sí.
- [ ] 1.6 Documentar en `docs/api.md` las respuestas 403 y 409 de `PATCH /admin/accounts/{id}/suspension` y la excepción de la suspensión automática. Verificar que las filas del documento coinciden con el comportamiento probado.

## 2. Script de administración

- [ ] 2.1 Crear `ops/sql/bootstrap-admin.sql` con los modos `create`, `promote`, `recover` y `block`, validación de parámetros (modo, teléfono, nombre), vista previa por defecto (`ROLLBACK`) y `COMMIT` solo con `apply=yes`, revocación de `refresh_tokens`, contraseña inutilizable y registro en `moderation_actions` con actor `SYSTEM_BOOTSTRAP`, todo en una transacción con `ON_ERROR_STOP`. Verificar ejecutándolo a mano con `psql` contra la base local de Compose en cada modo, con y sin `apply=yes`.
- [ ] 2.2 Crear `BootstrapAdminScriptTest` (integración, se omite sin Docker) que copia el script al contenedor y lo ejecuta con `psql`. Verificar: alta de cuenta nueva (roles, estado, teléfono verificado, historial), alta repetida sin cambios, alta sobre cuenta común rechazada, promoción sin tocar contraseña ni estado, recuperación de cuenta suspendida (activa, sesiones revocadas, contraseña anterior inútil), bloqueo del único administrador (suspendida, sin `ADMIN`, con `USER`), vista previa sin cambios, y parámetros inválidos sin cambios.
- [ ] 2.3 Probar el primer ingreso de punta a punta en `BootstrapAdminScriptTest`: tras el alta, el login con cualquier contraseña responde 401 y no 500; se solicita la recuperación, se captura el código del canal y se confirma con una contraseña nueva; el login posterior tiene éxito con rol `ADMIN`. Verificar que la prueba pasa.

## 3. Documentación del procedimiento

- [ ] 3.1 Crear `docs/ops-admin-recovery.md`: cuándo usar cada modo, vista previa y `apply=yes`, cómo correr `psql` (instalado o con `docker run postgres:16-alpine`), teléfono exacto, de dónde sale el código de recuperación, verificación de identidad previa, recomendación de dos administradores, terminología plataforma/entidad y qué hacer si se pierde todo acceso. Verificar que cada comando documentado se ejecuta tal cual contra la base local.
- [ ] 3.2 Enlazar el procedimiento desde `docs/deploy-render.md` (paso de crear el primer administrador antes de abrir el piloto) y actualizar `docs/TODO.md` (quitar el pendiente del script y dejar los abiertos). Verificar que los enlaces resuelven.

## 4. Verificación integrada

- [ ] 4.1 Con Compose (perfil no `local` y `APP_VERIFICATION_SENDER=log`), crear un administrador con el script, solicitar la recuperación por la API, leer `VERIFICATION_CODE` en el log, confirmar, iniciar sesión y llamar a un endpoint `/api/admin/**` con el token. Verificar que responde 200 y que sin ser administrador responde 403.
- [ ] 4.2 Ejecutar `openspec validate bootstrap-platform-admin --strict` y la suite completa del backend; verificar que ambas pasan.

## Workflow follow-up

- La pantalla de recuperación (`add-password-recovery-ui`) debe estar desplegada para que el primer ingreso se haga desde la interfaz; hasta entonces el flujo se prueba por la API.
- Archivar el change tras la revisión.
