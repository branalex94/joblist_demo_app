package co.brandon.bolsatrabajo.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import co.brandon.bolsatrabajo.PostgresIntegrationTest;

/**
 * Sobre un PostgreSQL vacío, Flyway aplica todas las migraciones y Hibernate
 * ({@code ddl-auto=validate}) comprueba que cada entidad coincide con el esquema resultante.
 * Falla si una entidad cambia sin su migración. El arranque (perfil distinto de {@code local}) lo
 * provee {@link PostgresIntegrationTest}.
 */
class SchemaMigrationTest extends PostgresIntegrationTest {
    @Autowired private Flyway flyway;

    @Test
    void migrationsBuildTheSchemaThatTheEntitiesExpect() {
        MigrationInfo[] applied = flyway.info().applied();

        assertThat(applied).isNotEmpty();
        assertThat(applied[0].getVersion().getVersion()).isEqualTo("1");
        assertThat(Arrays.stream(applied).map(MigrationInfo::getState))
                .allMatch(state -> state == MigrationState.SUCCESS);
        assertThat(flyway.info().pending()).isEmpty();
    }
}
