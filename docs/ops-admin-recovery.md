# Acceso administrativo: alta, recuperación y bloqueo

Procedimiento del **operador** para crear el primer administrador y para recuperar o cortar el acceso administrativo. La aplicación no tiene pantalla ni endpoint para esto a propósito: se hace con el script [`ops/sql/bootstrap-admin.sql`](../ops/sql/bootstrap-admin.sql), ejecutado a mano por quien tiene acceso a la base de datos.

> El script **nunca recibe ni guarda contraseñas**. Deja la cuenta con una contraseña inutilizable; la persona fija la suya con "¿Olvidaste tu contraseña?" y el operador le entrega el código que el backend escribe en el log (canal provisional, ver [deploy-render.md](deploy-render.md#entrega-manual-de-códigos-de-verificación-piloto-cerrado)).

## Conceptos

| Término | Significado |
|---|---|
| Operador | Persona técnica con acceso a la base de datos y a los logs del backend de **esa** instancia. |
| Administrador | Cuenta con rol `ADMIN` dentro de una instancia. |
| Administrador de plataforma / de entidad | Con una instancia por entidad (alcaldía, SENA), cada despliegue tiene sus propios administradores. Hoy solo existe `ADMIN`; la distinción es conceptual: el operador técnico crea al administrador de la entidad. |

## Los cuatro modos

| Modo | Cuándo usarlo | Qué hace |
|---|---|---|
| `create` | Primer administrador, o uno nuevo con un teléfono que no tiene cuenta | Crea la cuenta `ACTIVE`, con teléfono verificado, roles `USER` y `ADMIN` y contraseña inutilizable. Si el teléfono ya es de un administrador, no cambia nada. Si es de una cuenta común, falla e indica `promote`. |
| `promote` | Una persona ya registrada debe ser administradora | Agrega `ADMIN` sin tocar su contraseña, estado ni sesiones. |
| `recover` | El administrador perdió el acceso, o hay que restablecer una cuenta bloqueada | Garantiza `ADMIN`, deja la cuenta `ACTIVE` con teléfono verificado, **invalida su contraseña** y **revoca sus sesiones**. |
| `block` | Cuenta administradora comprometida | Suspende la cuenta de forma permanente, revoca sus sesiones y le quita `ADMIN` (conserva los demás roles). **Funciona aunque sea el único administrador.** |

Todos los modos registran la acción en el historial de moderación con actor `SYSTEM_BOOTSTRAP` y se ejecutan en una sola transacción: o se aplica todo o nada.

### Vista previa y confirmación

Sin `apply=yes`, el script muestra el estado de la cuenta **antes** y **después** y revierte los cambios. Ejecútalo siempre primero así, revisa el resultado, y repite el mismo comando agregando `apply=yes`.

### Parámetros

| Variable | Obligatoria | Detalle |
|---|---|---|
| `mode` | Sí | `create`, `promote`, `recover` o `block` |
| `phone` | Sí | El teléfono **exacto** que la persona escribirá al iniciar sesión. La aplicación lo compara tal cual: `+573001234567` y `573001234567` son cuentas distintas. |
| `full_name` | Solo en `create` | De 2 a 120 caracteres |
| `apply` | No | `yes` para guardar. Cualquier otro valor, o ninguno, es vista previa. |

Un modo desconocido, un teléfono con formato inválido o un `create` sin nombre se rechazan antes de tocar datos (el comando termina con código de salida 3).

## Cómo ejecutarlo

Necesitas la cadena de conexión de la base de **esa** instancia. En Render está en la página de la base de datos Postgres (**Connect → External**); si Render pide autorizar tu IP, agrégala en el control de acceso de la base. Guárdala en una variable de entorno de tu sesión y **no la pegues en chats ni en tickets**.

### A. Con `psql` instalado

```powershell
$env:DATABASE_URL = 'postgresql://USUARIO:CLAVE@HOST:5432/BASE'
psql $env:DATABASE_URL -v mode=create -v phone=+573001234567 -v "full_name=Ana Torres" -f ops/sql/bootstrap-admin.sql
```

```bash
export DATABASE_URL='postgresql://USUARIO:CLAVE@HOST:5432/BASE'
psql "$DATABASE_URL" -v mode=create -v phone=+573001234567 -v "full_name=Ana Torres" -f ops/sql/bootstrap-admin.sql
```

### B. Sin `psql`, con Docker

Monta la carpeta del script en lugar de redirigir la entrada: así los acentos llegan intactos en PowerShell. Pasa `psql` directamente como comando del contenedor, sin `sh -c`: Windows PowerShell 5.1 parte mal los comandos anidados entre comillas y `psql` terminaría ejecutándose sin argumentos, con código de salida 0 y sin hacer nada. **Siempre comprueba que la salida muestre "Estado ANTES" y "Estado DESPUÉS".**

```powershell
$env:DATABASE_URL = 'postgresql://USUARIO:CLAVE@HOST:5432/BASE'
docker run --rm -v "${PWD}/ops/sql:/sql:ro" postgres:16-alpine psql $env:DATABASE_URL -v mode=create -v phone=+573001234567 -v "full_name=Ana Torres" -f /sql/bootstrap-admin.sql
```

```bash
export DATABASE_URL='postgresql://USUARIO:CLAVE@HOST:5432/BASE'
docker run --rm -v "$PWD/ops/sql:/sql:ro" postgres:16-alpine psql "$DATABASE_URL" -v mode=create -v phone=+573001234567 -v "full_name=Ana Torres" -f /sql/bootstrap-admin.sql
```

### C. Base local de Docker Compose (desarrollo y pruebas)

```powershell
docker compose cp ops/sql/bootstrap-admin.sql db:/tmp/bootstrap-admin.sql
docker compose exec db psql -U postgres -d bolsa_trabajo -v mode=create -v phone=+573001234567 -v "full_name=Ana Torres" -f /tmp/bootstrap-admin.sql
```

En los ejemplos se usa `mode=create`; cambia `mode` y los parámetros según el caso. Para aplicar, agrega `-v apply=yes` al mismo comando.

## Primer administrador, paso a paso

1. **Confirma la identidad.** Quien recibirá el código de recuperación se convierte en el administrador: asegúrate, por otro medio (en persona o por una llamada), de que la persona es quien debe ser y de cuál es su teléfono exacto.
2. **Vista previa.** Ejecuta `mode=create` sin `apply`. Revisa que `phone` sea el correcto y que "Estado DESPUÉS" muestre `ACTIVE`, `ADMIN,USER` y `password_unusable = t`.
3. **Aplica.** Repite el comando con `-v apply=yes`. Debe terminar con `APLICADO`.
4. **La persona pide su código.** Desde "¿Olvidaste tu contraseña?" en la pantalla de inicio de sesión (`/recovery`), con su teléfono. La pantalla siempre muestra el mismo mensaje, exista o no la cuenta y se haya enviado o no el código: **no confirma que algo se envió**, así que el operador revisa el log (paso siguiente) en lugar de fiarse de la pantalla.
5. **Entrega el código.** Abre los logs del backend (en Render, la pestaña **Logs** del servicio), busca `VERIFICATION_CODE phone=<teléfono>`, toma la línea más reciente y entrégale el código a la persona por un medio directo. Vence a los **10 minutos**; el reenvío espera 60 s y se permiten 3 envíos por cada 15 minutos (superado el tope, no se emite código y la pantalla no lo avisa). Si la persona cerró la pestaña, no necesita pedir otro código: puede abrir `/recovery/confirm` (o usar «Ya tengo un código» en la solicitud), escribir su teléfono y el código.
6. **La persona fija su contraseña** (de 12 a 72 caracteres) en `/recovery/confirm` y la pantalla la lleva al inicio de sesión. Un código incorrecto, vencido o con los 5 intentos agotados se muestra igual («inválido o venció»); debe pedir otro. Tras iniciar sesión aterriza en `/offers`: verifica que ve las pantallas de administración desde sus enlaces.
7. **Crea un segundo administrador** repitiendo el procedimiento con otro teléfono. Operar con al menos dos reduce el riesgo de quedar sin acceso, y un administrador puede suspender a otro desde la interfaz mientras quede uno activo.

## Emergencias

| Situación | Qué hacer |
|---|---|
| El administrador olvidó su contraseña | Que use "¿Olvidaste tu contraseña?". Si no puede, `recover`. |
| El administrador está suspendido o no puede entrar | `recover` y repetir los pasos 4 a 6. |
| La cuenta puede estar comprometida | `block` de inmediato (vista previa y luego `apply=yes`). Después, `create` o `recover` para la persona de confianza que la reemplaza. |
| El administrador perdió su teléfono | Crear otra cuenta con `create` usando el teléfono nuevo y, si el viejo número pudo caer en otras manos, `block` de la cuenta anterior. |
| Nadie puede entrar a la administración | `create` (o `recover` si la cuenta existe). La plataforma sigue funcionando para los usuarios mientras tanto. |

## Verificar el resultado

El propio script imprime el estado final de la cuenta. Para revisarlo después:

```sql
SELECT u.id, u.phone, u.status, u.phone_verified, string_agg(r.role, ',' ORDER BY r.role) AS roles
  FROM user_accounts u LEFT JOIN account_roles r ON r.account_id = u.id
 WHERE u.phone = '+573001234567' GROUP BY u.id;

SELECT created_at, actor_id, action, target_id FROM moderation_actions
 WHERE actor_id = 'SYSTEM_BOOTSTRAP' ORDER BY id DESC;
```

## Qué esperar

- **Sesiones abiertas.** `recover` y `block` revocan los tokens de renovación; un token de acceso ya emitido puede seguir funcionando hasta 1 hora, salvo que la cuenta quede suspendida (`block`), caso en que la aplicación la rechaza en la siguiente petición.
- **Promoción.** Los roles viajan dentro del token de acceso: una persona con sesión abierta obtiene los permisos de administrador al renovar la sesión o al iniciar sesión de nuevo.
- **Reglas de la aplicación.** Un moderador no puede suspender a un administrador, nadie puede suspender al último administrador activo y la suspensión automática no se aplica a administradores (ver [api.md](api.md#protección-de-cuentas-administradoras)). Estas reglas no limitan al operador: `block` sigue disponible.

## Qué no hacer

- No guardes ni envíes contraseñas: el procedimiento está pensado para que nadie, ni el operador, las conozca.
- No edites `user_accounts` ni `account_roles` a mano: el script valida, audita y revierte si algo falla.
- No ejecutes con `apply=yes` sin haber visto antes la vista previa.
- No conviertas este script en una migración de Flyway: contiene decisiones sobre personas concretas.
