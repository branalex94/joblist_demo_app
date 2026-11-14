-- ============================================================================
-- bootstrap-admin.sql — alta, promoción, recuperación y bloqueo de administradores
-- ============================================================================
-- Script de OPERACIÓN para psql. NO es una migración de Flyway: contiene decisiones sobre
-- personas concretas y se ejecuta a mano. Ver docs/ops-admin-recovery.md.
--
-- Parámetros (variables de psql):
--   mode       obligatorio: create | promote | recover | block
--   phone      obligatorio: el teléfono EXACTO que la persona escribirá al iniciar sesión
--              (la aplicación lo compara tal cual: +573001234567 y 573001234567 son cuentas distintas)
--   full_name  obligatorio solo en mode=create (2 a 120 caracteres)
--   apply      yes para confirmar. Sin él, el script muestra el cambio previsto y lo revierte.
--
-- Modos:
--   create   crea la cuenta (ACTIVE, teléfono verificado, roles USER y ADMIN, contraseña inutilizable).
--            Si el teléfono ya es de un administrador no cambia nada; si es de una cuenta común, falla
--            e indica usar promote.
--   promote  agrega el rol ADMIN a una cuenta existente sin tocar contraseña, estado ni sesiones.
--   recover  garantiza ADMIN, deja la cuenta ACTIVE con teléfono verificado, invalida su contraseña
--            y revoca sus sesiones. También restablece una cuenta bloqueada con mode=block.
--   block    cuenta comprometida: suspende de forma permanente, revoca sesiones y quita ADMIN
--            (conserva los demás roles). Funciona aunque sea el único administrador.
--
-- Este script nunca recibe ni guarda contraseñas. Quien queda con la contraseña inutilizable fija la
-- suya con "¿Olvidaste tu contraseña?"; el operador le entrega el código que el backend escribe en el log.
--
-- Ejemplos:
--   psql "$DATABASE_URL" -v mode=create -v phone=+573001234567 -v full_name="Ana Torres" -f bootstrap-admin.sql
--   psql "$DATABASE_URL" -v mode=create -v phone=+573001234567 -v full_name="Ana Torres" -v apply=yes -f bootstrap-admin.sql
-- ============================================================================

\set ON_ERROR_STOP on
\set QUIET on

-- Valores por defecto para los parámetros que no se pasaron.
\if :{?mode}
\else
  \set mode ''
\endif
\if :{?phone}
\else
  \set phone ''
\endif
\if :{?full_name}
\else
  \set full_name ''
\endif
\if :{?apply}
\else
  \set apply 'no'
\endif

BEGIN;
SET LOCAL lock_timeout = '10s';

-- Los parámetros pasan a la transacción como valores de configuración locales: psql no sustituye
-- variables dentro de los bloques DO, y así el valor nunca se interpreta como SQL.
SELECT set_config('bootstrap.mode', :'mode', true) AS _mode,
       set_config('bootstrap.phone', :'phone', true) AS _phone,
       set_config('bootstrap.full_name', :'full_name', true) AS _full_name \gset

-- 1. Validación de parámetros, antes de leer o escribir datos.
DO $validate$
DECLARE
    v_mode text := current_setting('bootstrap.mode');
    v_phone text := current_setting('bootstrap.phone');
    v_name text := btrim(current_setting('bootstrap.full_name'));
BEGIN
    IF v_mode NOT IN ('create', 'promote', 'recover', 'block') THEN
        RAISE EXCEPTION 'Modo inválido "%": usa -v mode=create, promote, recover o block.', v_mode;
    END IF;
    IF v_phone !~ '^\+?[1-9][0-9]{7,14}$' THEN
        RAISE EXCEPTION 'Teléfono inválido "%": usa -v phone=+573001234567 (de 8 a 15 dígitos, con + opcional).', v_phone;
    END IF;
    IF v_mode = 'create' AND (length(v_name) < 2 OR length(v_name) > 120) THEN
        RAISE EXCEPTION 'El modo create requiere -v full_name="Nombre Apellido" (de 2 a 120 caracteres).';
    END IF;
END
$validate$;

\echo
\echo '--- Estado ANTES ---'
SELECT u.id, u.phone, u.full_name, u.status, u.phone_verified,
       (u.password_hash = '!UNUSABLE') AS password_unusable,
       string_agg(r.role, ',' ORDER BY r.role) AS roles
  FROM user_accounts u
  LEFT JOIN account_roles r ON r.account_id = u.id
 WHERE u.phone = :'phone'
 GROUP BY u.id;

-- 2. Operación. Todo o nada: cualquier excepción deshace la transacción completa.
DO $operate$
DECLARE
    c_unusable_hash constant text := '!UNUSABLE';
    v_mode text := current_setting('bootstrap.mode');
    v_phone text := current_setting('bootstrap.phone');
    v_name text := btrim(current_setting('bootstrap.full_name'));
    v_now timestamptz := now();
    v_id bigint;
    v_status text;
    v_is_admin boolean := false;
    v_revoked integer := 0;
    v_action text;
    v_reason text;
BEGIN
    SELECT id, status INTO v_id, v_status FROM user_accounts WHERE phone = v_phone FOR UPDATE;
    IF v_id IS NOT NULL THEN
        v_is_admin := EXISTS (SELECT 1 FROM account_roles WHERE account_id = v_id AND role = 'ADMIN');
    END IF;

    IF v_mode = 'create' THEN
        IF v_id IS NULL THEN
            INSERT INTO user_accounts (phone_verified, created_at, updated_at, phone, status, password_hash, full_name)
            VALUES (true, v_now, v_now, v_phone, 'ACTIVE', c_unusable_hash, v_name)
            RETURNING id INTO v_id;
            INSERT INTO account_roles (account_id, role) VALUES (v_id, 'USER'), (v_id, 'ADMIN');
            v_action := 'ADMIN_CREATED';
            v_reason := 'Alta del administrador desde el script de operación';
        ELSIF v_is_admin THEN
            RAISE NOTICE 'La cuenta % ya es administradora: no se cambia nada.', v_id;
            RETURN;
        ELSE
            RAISE EXCEPTION 'El teléfono % ya tiene una cuenta (id %) sin rol ADMIN: usa -v mode=promote.', v_phone, v_id;
        END IF;

    ELSIF v_mode = 'promote' THEN
        IF v_id IS NULL THEN
            RAISE EXCEPTION 'No existe una cuenta con el teléfono %: usa -v mode=create.', v_phone;
        ELSIF v_is_admin THEN
            RAISE NOTICE 'La cuenta % ya es administradora: no se cambia nada.', v_id;
            RETURN;
        END IF;
        INSERT INTO account_roles (account_id, role) VALUES (v_id, 'ADMIN');
        UPDATE user_accounts SET updated_at = v_now WHERE id = v_id;
        v_action := 'ADMIN_PROMOTED';
        v_reason := 'Promoción a administrador desde el script de operación';
        IF v_status <> 'ACTIVE' THEN
            RAISE NOTICE 'La cuenta % está en estado %: no podrá iniciar sesión hasta que uses -v mode=recover.', v_id, v_status;
        END IF;
        RAISE NOTICE 'Si la persona tiene una sesión abierta, verá los permisos de administrador al renovarla o al iniciar sesión de nuevo.';

    ELSIF v_mode = 'recover' THEN
        IF v_id IS NULL THEN
            RAISE EXCEPTION 'No existe una cuenta con el teléfono %: usa -v mode=create.', v_phone;
        END IF;
        INSERT INTO account_roles (account_id, role) VALUES (v_id, 'USER'), (v_id, 'ADMIN') ON CONFLICT DO NOTHING;
        UPDATE user_accounts
           SET status = 'ACTIVE', phone_verified = true, suspended_until = NULL, suspension_reason = NULL,
               password_hash = c_unusable_hash, updated_at = v_now
         WHERE id = v_id;
        UPDATE refresh_tokens SET revoked = true WHERE subject = v_id::text AND revoked = false;
        GET DIAGNOSTICS v_revoked = ROW_COUNT;
        RAISE NOTICE 'Sesiones revocadas: %.', v_revoked;
        v_action := 'ADMIN_RECOVERED';
        v_reason := 'Recuperación del acceso administrativo desde el script de operación';

    ELSE -- block
        IF v_id IS NULL THEN
            RAISE EXCEPTION 'No existe una cuenta con el teléfono %.', v_phone;
        ELSIF NOT v_is_admin THEN
            RAISE EXCEPTION 'La cuenta % no es administradora: suspéndela desde la interfaz de moderación.', v_id;
        END IF;
        v_reason := 'Cuenta administradora bloqueada desde el script de operación';
        UPDATE user_accounts
           SET status = 'SUSPENDED', suspended_until = NULL, suspension_reason = v_reason, updated_at = v_now
         WHERE id = v_id;
        DELETE FROM account_roles WHERE account_id = v_id AND role = 'ADMIN';
        INSERT INTO account_roles (account_id, role) VALUES (v_id, 'USER') ON CONFLICT DO NOTHING;
        UPDATE refresh_tokens SET revoked = true WHERE subject = v_id::text AND revoked = false;
        GET DIAGNOSTICS v_revoked = ROW_COUNT;
        RAISE NOTICE 'Sesiones revocadas: %.', v_revoked;
        v_action := 'ADMIN_BLOCKED';
    END IF;

    INSERT INTO moderation_actions (created_at, target_type, actor_id, action, target_id, reason)
    VALUES (v_now, 'USER', 'SYSTEM_BOOTSTRAP', v_action, v_id::text, v_reason);
END
$operate$;

\echo
\echo '--- Estado DESPUÉS ---'
SELECT u.id, u.phone, u.full_name, u.status, u.phone_verified,
       (u.password_hash = '!UNUSABLE') AS password_unusable,
       string_agg(r.role, ',' ORDER BY r.role) AS roles
  FROM user_accounts u
  LEFT JOIN account_roles r ON r.account_id = u.id
 WHERE u.phone = :'phone'
 GROUP BY u.id;

-- 3. Confirmación explícita: solo apply=yes guarda los cambios.
SELECT (:'apply' = 'yes') AS apply_changes \gset
\if :apply_changes
  COMMIT;
  \echo
  \echo 'APLICADO: los cambios quedaron guardados.'
\else
  ROLLBACK;
  \echo
  \echo 'VISTA PREVIA: no se guardó ningún cambio. Repite el comando con -v apply=yes para aplicarlo.'
\endif
