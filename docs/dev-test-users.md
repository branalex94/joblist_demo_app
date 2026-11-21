# Usuarios de desarrollo (descartables)

Registro de las cuentas que se crean a mano en la base **local** de Docker Compose para probar la interfaz. Son descartables: desaparecen con `docker compose down -v` y se pueden recrear en cualquier momento.

> **Solo desarrollo local.** Nunca crees estas cuentas, ni reutilices su contraseña, en Render ni en una instancia de una entidad. Los roles `ADMIN` y `MODERATOR` se asignaron por SQL directo sobre la base local; en una instancia real se usa el procedimiento de [ops-admin-recovery.md](ops-admin-recovery.md).

## Contraseña común

Todas las cuentas de este registro usan la contraseña `DevPass-2026!`, salvo que la fila indique otra.

## Cuentas activas

Creadas el 2026-11-21 para el recorrido manual de `add-public-and-user-dashboards` (tarea 4.2).

| Usuario | Teléfono | Roles | Para qué sirve | Datos que tiene |
|---|---|---|---|---|
| Dev Vacío | `+573100000001` | USER | Dashboard de usuario con **todas las secciones vacías**; cabecera a 600 px, cierre de sesión e inicio de sesión sin ruta de origen | Solo registrada y verificada: sin ofertas, postulaciones, perfil laboral ni avisos |
| Dev Completo | `+573100000002` | USER (empresa verificada) | Dashboard de usuario **con datos** en todas las secciones; fallo simulado de avisos (bloquear `notifications/mine` en DevTools) | 7 ofertas: 2 `ACTIVE`, 1 `PENDING_REVIEW`, 1 `REJECTED`, 1 `HIDDEN`, 2 `CLOSED` (una por el titular y otra por moderación), suficientes para comprobar el corte a 5 y el total. 3 postulaciones a ofertas de Dev Empresa (`SUBMITTED`, `ACCEPTED`, `REJECTED`). Perfil laboral disponible y visible. 8 avisos de moderación (aprobaciones, un rechazo, un ocultamiento y un cierre). Recibió 1 postulación de Dev Empresa en «Auxiliar de bodega». Empresa: «Ferretería Dev Completo» |
| Dev Empresa | `+573100000003` | USER (empresa verificada) | Ofertas ajenas para postularse, postulaciones recibidas y ofertas recientes en el dashboard público | 3 empleos y 1 servicio, todos `ACTIVE`. Recibió las 3 postulaciones de Dev Completo. 4 avisos (aprobaciones). Empresa: «Comercial Dev Empresa» |
| Dev Admin | `+573100000004` | USER, ADMIN | Enlace «Moderación» en la cabecera; aprobar y moderar datos de prueba | Aprobó las empresas y ofertas anteriores |
| Dev Moderador | `+573100000005` | USER, MODERATOR | Enlace «Moderación» en la cabecera con el otro rol administrativo | Ninguno |

Categorías legibles creadas para estos datos: «Comercio», «Construcción» y «Servicios del hogar». El resto de categorías `E2E Categoria …` las deja `scripts/e2e-api.ps1`.

Los teléfonos `+5730099900XX` y `+57300555XXXX` ya tienen cuentas de otras pruebas; por eso estas usan el rango `+5731000000XX`.

## Cómo crear una cuenta nueva

1. Regístrala desde la interfaz (`/register`) o con `POST /api/auth/register`.
2. Lee el código de verificación en el log del backend:

   ```powershell
   docker compose logs backend | Select-String 'VERIFICATION_CODE phone=\+573100000006'
   ```

3. Verifica el teléfono en la interfaz o con `POST /api/auth/verify-phone`.
4. Si necesita un rol administrativo, agrégalo en la base local y vuelve a iniciar sesión:

   ```powershell
   docker compose exec -T db psql -U postgres -d bolsa_trabajo -c "INSERT INTO account_roles (account_id, role) SELECT id, 'ADMIN' FROM user_accounts WHERE phone = '+573100000006' ON CONFLICT DO NOTHING;"
   ```

   Cambia `ADMIN` por `MODERATOR` según el caso.

5. Agrega una fila en la tabla de arriba, con la fecha y el motivo.

> Si creas datos con un script de PowerShell 5.1 que tenga tildes, guárdalo como UTF-8 **con BOM**. Sin BOM, PowerShell lo lee como ANSI y los textos llegan dañados a la base (por ejemplo, `ConstrucciÃ³n`).

## Cuentas retiradas

Cuando una cuenta deje de existir (por ejemplo, tras `docker compose down -v`) o ya no sirva, muévela aquí con la fecha.

| Usuario | Teléfono | Retirada | Motivo |
|---|---|---|---|
