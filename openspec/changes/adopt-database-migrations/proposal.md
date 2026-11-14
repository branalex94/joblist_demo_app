# Proposal

## Why

El esquema se gestiona con `spring.jpa.hibernate.ddl-auto=update`, que no migra datos, no elimina ni renombra columnas y no deja historial. Varios changes necesitan migraciones de datos:
- `split-report-categories`: valores de categorías
- `show-address-to-verified-users`: `address` → `locationReference`
- `clarify-publisher-eligibility`: ofertas `JOB` existentes
- `limit-review-to-new-publishers`: `approvedAt` retroactivo

Además, todavía no hay despliegue en producción. Conviene que el primero (Render u otro proveedor) y cada instancia por entidad (`support-per-entity-deployment`) creen el esquema desde migraciones versionadas, sin depender de que Hibernate lo genere.

## What Changes

- Agregar Flyway al backend.
- Generar una migración de línea base (`V1__baseline.sql`) que represente el esquema actual, revisada a mano a partir del esquema que generan las entidades sobre una base vacía.
- Producción y nuevas instancias parten de una base vacía: Flyway aplica `V1..Vn` al arrancar.
- Adoptar con `baselineOnMigrate` solo los volúmenes locales de desarrollo existentes, activado únicamente en `docker-compose.yml`.
- Cambiar `ddl-auto` a `validate` en todos los perfiles, incluido `local`.
- Agregar una prueba de integración que aplique las migraciones y valide las entidades contra PostgreSQL real.
- Documentar las convenciones (un archivo versionado por cambio de esquema o datos, nunca editar migraciones aplicadas) y la configuración del primer despliegue.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

Ninguna. Es un cambio de infraestructura sin cambio de comportamiento (`skip_specs: true` en `.openspec.yaml`).

## Impact

- Backend: `pom.xml` (starter de Flyway, `flyway-database-postgresql`, Testcontainers para pruebas), `src/main/resources/db/migration/`, `application.properties`.
- Pruebas: nueva prueba de integración con PostgreSQL en Testcontainers (requiere Docker; se omite si no está disponible).
- Operación: `docker-compose.yml` adopta el volumen local; `docs/deploy-render.md` queda con la configuración definitiva para el primer despliegue.
- Debe ir **antes** de los changes que migran datos.

## Configuración para producción

| Variable | Valor | Uso |
|---|---|---|
| `JPA_DDL_AUTO` | `validate` (valor por defecto; puede omitirse) | Hibernate solo valida el esquema |
| `SPRING_FLYWAY_BASELINE_ON_MIGRATE` | **no definir** | Solo para adoptar bases creadas fuera de Flyway; producción parte vacía |

- Base PostgreSQL vacía en el primer despliegue.
- Respaldo de la base antes de cada despliegue con migraciones nuevas, una vez que haya datos reales.

## Pendientes

Ninguno.
