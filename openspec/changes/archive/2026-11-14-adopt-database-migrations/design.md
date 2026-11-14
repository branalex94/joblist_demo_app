# Design

## Context

Ver `proposal.md` (Why) para la motivación.

Estado actual relevante:
- Backend Spring Boot 4.1 / Java 17 con Spring Data JPA y PostgreSQL 16. El esquema lo genera Hibernate con `spring.jpa.hibernate.ddl-auto=${JPA_DDL_AUTO:update}`.
- 13 tablas mapeadas por entidades: `user_accounts`, `account_roles`, `verification_codes`, `refresh_tokens`, `company_verifications`, `offer_categories`, `job_offers`, `job_seeker_profiles`, `job_applications`, `moderation_reports`, `moderation_actions`, `moderation_notices`, `moderation_appeals`.
- La única base existente que hay que adoptar sin perder datos es la local de Docker Compose (volumen `bolsa-trabajo-data`), con datos de desarrollo de varias semanas.
- **Todavía no hay despliegue en producción** (Render u otro proveedor). El primer despliegue partirá de una base vacía, así que este change define la línea base que tendrá ese despliegue y cualquier instancia futura.
- `ddl-auto=update` nunca elimina columnas ni restricciones. Una base que lleva tiempo con `update` puede tener columnas o índices huérfanos de versiones anteriores de las entidades.
- Ninguna prueba actual usa una base de datos real: son pruebas unitarias con Mockito y `@WebMvcTest`. Hoy nada detecta que entidades y esquema se desalineen.

## Goals / Non-Goals

**Goals:**
- Que todo cambio de esquema y de datos sea un archivo versionado, revisable y aplicado en orden en todas las bases (local, el futuro despliegue de producción, instancias por entidad).
- Que el primer despliegue de producción, en el proveedor que sea, cree el esquema completo desde las migraciones sin pasos manuales ni errores de arranque.
- Adoptar la base local existente sin recrearla ni perder datos.
- Detectar en las pruebas cualquier diferencia entre entidades JPA y migraciones.

**Non-Goals:**
- Cambiar el modelo de datos. La línea base reproduce el esquema actual tal cual.
- Migraciones de datos de otros changes (`split-report-categories`, `show-address-to-verified-users`, etc.). Cada uno agregará su propia versión `V2+`.
- Ejecución de migraciones como paso separado del despliegue: se ejecutan al arrancar la aplicación.
- *Rollback* automático (`undo`). Flyway Community no lo ofrece; las correcciones se hacen con una nueva migración hacia adelante.

## Decisions

### 1. Flyway como herramienta de migraciones
Usar Flyway con migraciones SQL planas en `backend/src/main/resources/db/migration`, ejecutadas automáticamente por Spring Boot al iniciar.

- En Spring Boot 4 la autoconfiguración está modularizada: se requiere el starter de Flyway del propio Boot más `flyway-database-postgresql`, ambos con versión gestionada por el parent. La tarea de dependencias confirma el nombre exacto del artefacto.
- **Alternativa descartada: Liquibase.** Es más potente (changelogs en YAML/XML, rollback declarativo), pero agrega una abstracción sobre SQL que el proyecto no necesita. Flyway con SQL plano es más fácil de revisar y es lo que necesitan las migraciones de datos previstas.

### 2. Línea base generada desde las entidades, no desde una base existente
`V1__baseline.sql` se genera a partir de una base **vacía**:
1. levantar un PostgreSQL 16 temporal;
2. arrancar la aplicación contra él con `ddl-auto=create`;
3. ejecutar `pg_dump --schema-only --no-owner --no-privileges`;
4. limpiar el resultado: quitar `SET`, comentarios, `ALTER ... OWNER` y la tabla de Flyway si aparece, y dejar `CREATE TABLE`, secuencias/identidades, claves y restricciones legibles.

- **Por qué no desde la base local:** con `update` puede arrastrar columnas o índices de versiones anteriores de las entidades. La línea base debe describir lo que las entidades esperan hoy, ni más ni menos.
- Los nombres de restricciones que genera Hibernate (`UK...`, `FK...`) son deterministas, así que se conservan tal cual. No se renombran en este change para no cambiar el esquema.

### 3. Producción parte de una base vacía; `baselineOnMigrate` solo para volúmenes locales
- **Base vacía** (primer despliegue de producción en cualquier proveedor, nueva instancia por entidad, pruebas): Flyway ejecuta `V1` y luego las siguientes. Es el camino normal y no requiere configuración especial.
- **Base existente sin historial de Flyway** (hoy solo los volúmenes locales de desarrollo): con `spring.flyway.baseline-on-migrate=true` y `baseline-version=1`, Flyway registra `V1` como aplicada **sin ejecutarla** y sigue con `V2+`.
- La propiedad queda en `false` por defecto y solo `docker-compose.yml` la fija en `true`. Así los volúmenes de desarrollo existentes se adoptan sin intervención manual, y en un volumen nuevo no tiene efecto porque la base está vacía.
- En producción **nunca** se activa. Si quedara en `true`, una aplicación apuntada por error a una base no vacía ajena la "adoptaría" en silencio; con `false`, Flyway aborta el arranque y el error es evidente.
- El procedimiento de adopción se documenta de forma genérica por si alguna vez hay que incorporar una base creada fuera de Flyway.
- **Alternativa descartada: obligar a recrear el volumen local.** Funciona, pero hace perder los datos de desarrollo sin necesidad.

### 4. Verificación de deriva antes de adoptar una base existente
Antes de adoptar una base con datos, comparar su esquema con el de una base nueva migrada con `V1`: un `pg_dump --schema-only` de ambas y un `diff`. Hoy aplica a la base local de desarrollo.
- **Faltan columnas o tablas:** la base está detrás de las entidades. Se corrige antes de adoptar, o se recrea el volumen local.
- **Sobran columnas o índices** (residuos de `update`): se documentan. Si una columna sobrante es `NOT NULL` sin valor por defecto, rompería los `INSERT`. En local basta con recrear el volumen; no se crea una migración para corregir una base que solo existe en desarrollo.
- Se documenta en `docs/database-migrations.md`. No se automatiza: se ejecuta pocas veces y requiere criterio humano.

### 5. `ddl-auto=validate` en todos los perfiles, incluido `local`
Hibernate deja de modificar el esquema y solo valida que tablas y columnas mapeadas existan con tipos compatibles.
- Se aplica también en `local` (el proposal lo dejaba abierto). Si local siguiera con `update`, un desarrollador podría cambiar una entidad, verla funcionar en su máquina y olvidar la migración, y el fallo aparecería recién al desplegar.
- `JPA_DDL_AUTO` sigue siendo sobrescribible para diagnósticos puntuales, pero la documentación indica no usar `update` ni `create` fuera de pruebas desechables.

### 6. Prueba de integración del esquema con Testcontainers
Una prueba `@SpringBootTest` con PostgreSQL 16 en Testcontainers arranca el contexto completo:
- Flyway aplica todas las migraciones sobre una base vacía;
- Hibernate valida (`validate`) todas las entidades contra el resultado;
- se comprueba que la historia de Flyway contenga las versiones esperadas.

Si una entidad cambia sin su migración, esta prueba falla en `mvnw verify`.
- Se anota con `@Testcontainers(disabledWithoutDocker = true)`: sin Docker se omite en lugar de romper el build. Docker ya es requisito del proyecto (`docker-compose.yml`, `scripts/e2e-api.ps1`).
- Usa un perfil de prueba propio que provee claves JWT y desactiva lo que no aplica, para no depender del perfil `local`.
- **Alternativa descartada: H2 en memoria.** Sus tipos y DDL difieren de PostgreSQL, así que validaría algo distinto de lo que corre en producción.

### 7. Convenciones de migraciones
- Nombres `V<n>__<descripcion_snake_case>.sql`, con números consecutivos.
- Una migración aplicada **nunca se edita**: el checksum la protege y Flyway aborta el arranque si cambia. Los errores se corrigen con una migración nueva.
- Las migraciones de datos van en su propia versión, separadas de los cambios de estructura cuando sea posible.
- Cada change que toque entidades incluye su migración y debe pasar la prueba de la decisión 6.

## Risks / Trade-offs

- **[La línea base no coincide con el volumen local y `baselineOnMigrate` lo adopta igual]** → Comparación de deriva (decisión 4) durante la implementación. `validate` detecta columnas o tablas faltantes en el primer arranque. El peor caso es recrear el volumen de desarrollo.
- **[Columnas huérfanas `NOT NULL` en el volumen local rompen inserciones]** → La comparación de deriva las identifica; se resuelve recreando el volumen local.
- **[El primer despliegue de producción falla por configuración heredada]** (ej. `JPA_DDL_AUTO=update` copiado de la guía actual) → `docs/deploy-render.md` se actualiza con las variables definitivas. Con una base vacía, `validate` + Flyway crean el esquema en el primer arranque, y la instalación desde cero se prueba en local (tarea 3.3).
- **[El arranque falla en producción si una migración falla]** → Es el comportamiento deseado (no arrancar con un esquema a medias). PostgreSQL ejecuta cada migración en una transacción, así que una falla no deja cambios parciales de DDL. La corrección es una nueva migración más el redespliegue.
- **[La prueba con Testcontainers alarga el build y requiere Docker]** → Una sola prueba con un contenedor compartido (unos segundos); se omite sin Docker. En CI conviene un runner con Docker.
- **[Un desarrollador con un volumen local muy desalineado no puede arrancar con `validate`]** → La documentación indica cómo recrear el volumen local (`docker compose down -v`), con advertencia de pérdida de datos de desarrollo, o corregir con una migración.

## Migration Plan

1. **Implementación:** dependencias, `V1__baseline.sql` generado según la decisión 2, configuración (`validate`, `baseline-on-migrate=false` por defecto, `true` en Compose) y prueba de Testcontainers.
2. **Local:** `docker compose up -d --build` adopta el volumen existente. Verificar el historial (`flyway_schema_history` con la versión 1 como `BASELINE`) y ejecutar `scripts/e2e-api.ps1 -VerifyPersistence`.
3. **Primer despliegue de producción** (Render u otro proveedor; hoy no existe ninguno):
   1. crear una base PostgreSQL vacía;
   2. configurar `JPA_DDL_AUTO=validate` (o no definirla, porque es el valor por defecto) y **no** definir `SPRING_FLYWAY_BASELINE_ON_MIGRATE`;
   3. al arrancar, Flyway aplica `V1..Vn` y Hibernate valida;
   4. verificar el health check y que `flyway_schema_history` lista todas las versiones con éxito.
4. **Rollback:**
   - En local, si la adopción falla, eliminar `flyway_schema_history` y volver a la versión anterior, o recrear el volumen.
   - En producción, como la base parte vacía, una migración fallida aborta el arranque sin dejar cambios parciales. Se corrige con una nueva migración y se redespliega. Una vez que haya datos reales, cada despliegue con migraciones nuevas requiere respaldo previo.
5. **Nuevas instancias por entidad** (`support-per-entity-deployment`): mismo camino que el paso 3.
