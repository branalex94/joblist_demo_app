# Tasks

## 1. Dependencias

- [x] 1.1 Agregar al `backend/pom.xml` el starter de Flyway de Spring Boot 4 y `flyway-database-postgresql` (versiones gestionadas por el parent; confirmar el nombre del artefacto en la documentación de Boot 4.1) y las dependencias de prueba de Testcontainers para PostgreSQL y JUnit 5; verificar con `.\mvnw.cmd -q dependency:tree` que Flyway, el soporte PostgreSQL de Flyway y Testcontainers se resuelven, y que `.\mvnw.cmd -q compile` termina sin errores.

## 2. Línea base del esquema

- [x] 2.1 Generar el esquema actual desde las entidades (design, decisión 2):
  1. levantar un PostgreSQL 16 temporal vacío (contenedor desechable, distinto del volumen de Compose);
  2. arrancar el backend contra él con `JPA_DDL_AUTO=create`;
  3. exportar con `pg_dump --schema-only --no-owner --no-privileges`.

  Verificar que el volcado contiene las 13 tablas mapeadas (`user_accounts`, `account_roles`, `verification_codes`, `refresh_tokens`, `company_verifications`, `offer_categories`, `job_offers`, `job_seeker_profiles`, `job_applications`, `moderation_reports`, `moderation_actions`, `moderation_notices`, `moderation_appeals`).
- [x] 2.2 Crear `backend/src/main/resources/db/migration/V1__baseline.sql` a partir del volcado: quitar `SET`, comentarios de `pg_dump`, `OWNER` y privilegios, y conservar tablas, identidades, claves primarias y foráneas, restricciones únicas e índices con sus nombres. Verificar que el archivo se aplica sin errores sobre otro PostgreSQL 16 vacío (`psql -v ON_ERROR_STOP=1 -f`) y que `pg_dump --schema-only` de ese resultado coincide con el de 2.1 (`diff` sin diferencias de estructura).

## 3. Configuración

- [x] 3.1 En `application.properties`:
  - cambiar a `spring.jpa.hibernate.ddl-auto=${JPA_DDL_AUTO:validate}`;
  - agregar `spring.flyway.baseline-on-migrate=${SPRING_FLYWAY_BASELINE_ON_MIGRATE:false}` y `spring.flyway.baseline-version=1`;
  - confirmar que ningún perfil (`application-local.properties`) vuelve a activar `update` o `create`.

  Verificar con `.\mvnw.cmd -q test` que la suite existente sigue pasando.
- [x] 3.2 En `docker-compose.yml`, agregar `SPRING_FLYWAY_BASELINE_ON_MIGRATE: "true"` al servicio `backend` (adopción automática de volúmenes locales existentes, design, decisión 3). Verificar con `docker compose up -d --build` sobre el volumen actual:
  - el backend arranca;
  - `flyway_schema_history` contiene la versión `1` con tipo `BASELINE`;
  - `/api/public/health` responde 200.
- [x] 3.3 Verificar la instalación desde cero: en un proyecto de Compose aislado (`docker compose -p bolsa-flyway-check up -d --build`, que crea volúmenes nuevos), comprobar que Flyway ejecuta `V1` (tipo `SQL` en `flyway_schema_history`) y que la API responde 200. Luego eliminar ese proyecto con `docker compose -p bolsa-flyway-check down -v`.

## 4. Prueba de integración del esquema

- [x] 4.1 Crear `backend/src/test/java/co/brandon/bolsatrabajo/persistence/SchemaMigrationTest.java` (design, decisión 6):
  - `@SpringBootTest` con PostgreSQL 16 en Testcontainers, `@Testcontainers(disabledWithoutDocker = true)`;
  - propiedades de prueba que proveen claves JWT efímeras y `ddl-auto=validate`;
  - comprobar que el contexto arranca (Hibernate valida todas las entidades contra las migraciones) y que la historia de Flyway incluye `V1` aplicada con éxito.

  Verificar que pasa con `.\mvnw.cmd -q test -Dtest=SchemaMigrationTest`. Comprobar también que falla al agregar temporalmente una columna mapeada inexistente a una entidad, y revertir ese cambio.
- [ ] 4.2 Ejecutar la suite completa con `.\mvnw.cmd verify` y verificar que todas las pruebas pasan, incluida `SchemaMigrationTest`.

## 5. Documentación

- [x] 5.1 Crear `docs/database-migrations.md` con:
  - las convenciones (nombres `V<n>__descripcion.sql`, no editar migraciones aplicadas, migraciones de datos separadas, cada cambio de entidad con su migración y `SchemaMigrationTest` en verde);
  - cómo agregar una migración;
  - la configuración del primer despliegue de producción: base vacía, `JPA_DDL_AUTO=validate` o sin definir, sin `SPRING_FLYWAY_BASELINE_ON_MIGRATE`, y la verificación de `flyway_schema_history` y del health check;
  - el procedimiento genérico de adopción de una base creada fuera de Flyway (hoy solo los volúmenes locales): respaldo, comparación de deriva con `pg_dump --schema-only` + `diff`, y `SPRING_FLYWAY_BASELINE_ON_MIGRATE=true` solo durante la adopción;
  - el rollback;
  - cómo recrear el volumen local (`docker compose down -v`), con la advertencia de pérdida de datos.

  Verificar ejecutando en local la comparación de deriva del procedimiento, entre el volumen de desarrollo y una base nueva migrada, y registrando el resultado (diferencias encontradas o "sin diferencias").
- [x] 5.2 Actualizar `docs/api.md` (Configuración y seguridad), `docs/deploy-render.md` y `backend/README.md`, enlazando a `docs/database-migrations.md`. En `docs/deploy-render.md`: `JPA_DDL_AUTO=validate`, sin `SPRING_FLYWAY_BASELINE_ON_MIGRATE`, base vacía; eliminar "update para la primera prueba" y la recomendación pendiente de "usar una estrategia de migraciones". Verificar que ningún documento recomienda `JPA_DDL_AUTO=update` o `create` fuera de pruebas desechables (`grep -rn "ddl-auto\|JPA_DDL_AUTO" docs backend/README.md README.md`).

## 6. Integración

- [x] 6.1 Con el stack local adoptado (3.2), ejecutar `.\scripts\e2e-api.ps1 -VerifyPersistence` y verificar que termina con 0 fallidas.

## Workflow follow-up

- En el primer despliegue de producción (Render u otro proveedor), seguir la sección correspondiente de `docs/database-migrations.md`: base vacía, sin `SPRING_FLYWAY_BASELINE_ON_MIGRATE`, verificar `flyway_schema_history`.
- Marcar como resuelto el pendiente de migraciones en `docs/TODO.md`.
- Archivar el change con `/opsx:archive adopt-database-migrations` tras la revisión.
