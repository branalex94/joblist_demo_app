# Proposal

## Why

El esquema se gestiona con `spring.jpa.hibernate.ddl-auto=update` (y hay un comentario que sugiere usar `create` temporalmente). `update` no migra datos, no elimina ni renombra columnas y no deja historial; `create` borra la base en cada arranque. Varios changes necesitan migraciones de datos:
- `split-report-categories`: valores de categorías
- `show-address-to-verified-users`: `address` → `locationReference`
- `clarify-publisher-eligibility`: ofertas `JOB` existentes
- `limit-review-to-new-publishers`: `approvedAt` retroactivo

Un futuro modelo multi-tenant también exigiría migrar todas las tablas.

## What Changes

- Agregar Flyway al backend.
- Generar una migración de línea base (`V1__baseline.sql`) que represente el esquema actual, revisada a mano (no copiada sin revisar de lo que generó Hibernate).
- Usar `baselineOnMigrate` para adoptar la base de producción existente sin recrearla.
- Cambiar `ddl-auto` a `validate` en todos los perfiles excepto, opcionalmente, `local`.
- Quitar el comentario de "modo create temporalmente" y la posibilidad de `create` fuera de pruebas.
- Documentar la convención: un archivo versionado por cambio de esquema o datos, nunca editar migraciones aplicadas.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

Ninguna. Es un cambio de infraestructura sin cambio de comportamiento: se debe marcar `skip_specs: true` en `.openspec.yaml` al continuar con este change.

## Impact

- Backend: `pom.xml` (`flyway-core`, `flyway-database-postgresql`), `src/main/resources/db/migration/`, `application*.properties`.
- Tests: los tests de integración deben correr las migraciones (si usan H2, revisar compatibilidad o pasar a Testcontainers con PostgreSQL).
- Operación: el primer despliegue con Flyway debe ejecutarse con respaldo previo de la base.
- Debe ir **antes** de los changes que migran datos.

## Configuración para producción

| Variable | Valor | Uso |
|---|---|---|
| `JPA_DDL_AUTO` | `validate` | Hibernate solo valida el esquema |
| `SPRING_FLYWAY_BASELINE_ON_MIGRATE` | `true` (solo el primer despliegue) | Adoptar la base existente |
| `SPRING_FLYWAY_BASELINE_VERSION` | `1` | Versión de la línea base |

- Respaldo de la base de datos antes del primer despliegue.

## Pendientes

Ninguno.
