# Migraciones de base de datos

El esquema de PostgreSQL lo gestiona [Flyway](https://documentation.red-gate.com/flyway). Las migraciones son archivos SQL versionados en `backend/src/main/resources/db/migration` y se aplican automáticamente al arrancar el backend. Hibernate no modifica el esquema: con `spring.jpa.hibernate.ddl-auto=validate` (valor por defecto de `JPA_DDL_AUTO`) solo comprueba que las entidades coincidan con él, y el arranque falla si falta una tabla o columna.

## Convenciones

- Nombre: `V<n>__<descripcion_snake_case>.sql`, con `n` consecutivo (`V2__add_offer_contact_email.sql`).
- **Una migración aplicada nunca se edita.** Flyway guarda su checksum y aborta el arranque si cambia. Los errores se corrigen con una migración nueva.
- Las migraciones de datos (actualizar valores, rellenar columnas) van en su propia versión, separadas de los cambios de estructura cuando sea posible.
- Todo cambio en una entidad JPA (`@Entity`, `@Column`, `@Table`, enums persistidos) incluye su migración en el mismo commit.
- `V1__baseline.sql` es la línea base generada desde las entidades; no se modifica.

### Restricciones de enums

Hibernate crea un `CHECK (columna IN (...))` por cada enum persistido como texto (por ejemplo `job_offers_status_check` o `moderation_reports_category_check`). Al agregar, quitar o renombrar un valor del enum, la migración debe reemplazar la restricción:

```sql
ALTER TABLE moderation_reports DROP CONSTRAINT moderation_reports_category_check;
-- migrar los datos existentes, si cambian valores
ALTER TABLE moderation_reports
    ADD CONSTRAINT moderation_reports_category_check CHECK (category IN ('SPAM', 'OTHER', ...));
```

## Agregar una migración

1. Modificar la entidad.
2. Crear `V<n>__descripcion.sql` con el DDL o DML necesario.
3. Ejecutar `backend/mvnw.cmd test -Dtest=SchemaMigrationTest`. La prueba levanta PostgreSQL 16 con Testcontainers, aplica todas las migraciones y valida las entidades. Requiere Docker; sin Docker la prueba se omite.
4. Reconstruir el stack local (`docker compose up -d --build`): Flyway aplica la nueva versión sobre el volumen de desarrollo.

## Primer despliegue en producción

Válido para Render o cualquier otro proveedor, y para cada nueva instancia por entidad.

1. Crear una base PostgreSQL **vacía**.
2. Configurar el backend:
   - `JPA_DDL_AUTO=validate`, o no definirla (es el valor por defecto);
   - **no** definir `SPRING_FLYWAY_BASELINE_ON_MIGRATE`.
3. Desplegar. Al arrancar, Flyway aplica `V1..Vn` y Hibernate valida.
4. Verificar:
   - el health check `GET /api/public/health` responde 200;
   - `SELECT version, description, type, success FROM flyway_schema_history ORDER BY installed_rank;` lista todas las versiones con tipo `SQL` y `success = true`.

En los despliegues siguientes, Flyway aplica solo las versiones nuevas. Una vez que haya datos reales, respalda la base antes de cada despliegue que incluya migraciones.

## Adoptar una base creada fuera de Flyway

Solo para bases que ya tienen tablas pero no tienen `flyway_schema_history`. Hoy aplica únicamente a los volúmenes locales creados antes de adoptar Flyway; `docker-compose.yml` ya lo hace automáticamente con `SPRING_FLYWAY_BASELINE_ON_MIGRATE: "true"`.

1. **Respaldo:** `pg_dump -Fc` de la base.
2. **Comparación de deriva:** obtener el esquema de la base existente y el de una base nueva migrada con Flyway, y compararlos:

   ```powershell
   # Esquema de la base existente (ejemplo con el volumen local)
   docker compose exec -T db pg_dump -U postgres -d bolsa_trabajo --schema-only --no-owner --no-privileges |
     Select-String -NotMatch '^--|^$|restrict ' | Out-File existente.sql -Encoding utf8

   # Esquema de referencia: base vacía + migraciones
   docker run -d --rm --name flyway-ref -e POSTGRES_PASSWORD=ref -e POSTGRES_DB=ref postgres:16-alpine
   Start-Sleep 5
   Get-Content backend/src/main/resources/db/migration/V*.sql -Raw |
     docker exec -i flyway-ref psql -q -v ON_ERROR_STOP=1 -U postgres -d ref
   docker exec flyway-ref pg_dump -U postgres -d ref --schema-only --no-owner --no-privileges |
     Select-String -NotMatch '^--|^$|restrict ' | Out-File referencia.sql -Encoding utf8
   docker rm -f flyway-ref

   Compare-Object (Get-Content referencia.sql) (Get-Content existente.sql)
   ```

   - **Sin diferencias:** se puede adoptar. Si la base ya fue adoptada, la única diferencia esperada es la tabla `flyway_schema_history` y su índice.
   - **Faltan tablas o columnas en la base existente:** corregirla antes de adoptar. En desarrollo, lo más simple es recrear el volumen.
   - **Sobran columnas o índices** (residuos de `ddl-auto=update`): una columna sobrante `NOT NULL` sin valor por defecto rompe las inserciones y debe eliminarse; las demás pueden quedarse.
3. **Adopción:** arrancar una vez con `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true`. Flyway registra `V1` como `BASELINE` sin ejecutarla y aplica `V2+`.
4. **Verificar** `flyway_schema_history` (versión `1` con tipo `BASELINE`) y el health check.
5. Fuera de desarrollo, **retirar** `SPRING_FLYWAY_BASELINE_ON_MIGRATE` después de la adopción.

> No dejes `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` en producción: si la aplicación apuntara por error a otra base con tablas, Flyway la adoptaría en silencio en lugar de abortar el arranque.

Resultado de la comparación al adoptar Flyway (14/11/2026): antes de la adopción, el volumen local de desarrollo no tenía diferencias con `V1__baseline.sql`. Después de la adopción, la única diferencia es `flyway_schema_history`.

## Rollback

Flyway Community no deshace migraciones.

- **Migración fallida al arrancar:** PostgreSQL ejecuta cada migración en una transacción, así que no quedan cambios parciales y el backend no arranca. Se corrige con una nueva versión y se redespliega. Si la versión fallida quedó registrada como fallida en `flyway_schema_history`, elimina esa fila antes de redesplegar.
- **Migración aplicada que se quiere revertir:** se escribe una nueva migración que deshace el cambio. Si se perdieron datos, restaura desde el respaldo.
- **Adopción local fallida:** eliminar la tabla `flyway_schema_history` y repetir, o recrear el volumen.

## Recrear el volumen local

**Borra todos los datos de desarrollo** (cuentas, ofertas, postulaciones):

```powershell
docker compose down -v
docker compose up -d --build
```

Flyway crea el esquema desde `V1`. Para obtener una cuenta administradora, sigue [Cuenta administradora local](api.md#cuenta-administradora-local).
