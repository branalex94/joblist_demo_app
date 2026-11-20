package co.brandon.bolsatrabajo.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import co.brandon.bolsatrabajo.PostgresIntegrationTest;

/**
 * Sobre un PostgreSQL vacío, Flyway aplica todas las migraciones y Hibernate
 * ({@code ddl-auto=validate}) comprueba que cada entidad coincide con el esquema resultante.
 * Falla si una entidad cambia sin su migración. El arranque (perfil distinto de {@code local}) lo
 * provee {@link PostgresIntegrationTest}.
 */
class SchemaMigrationTest extends PostgresIntegrationTest {
    @Autowired private Flyway flyway;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void migrationsBuildTheSchemaThatTheEntitiesExpect() {
        MigrationInfo[] applied = flyway.info().applied();

        assertThat(applied).isNotEmpty();
        assertThat(applied[0].getVersion().getVersion()).isEqualTo("1");
        assertThat(Arrays.stream(applied).map(MigrationInfo::getState))
                .allMatch(state -> state == MigrationState.SUCCESS);
        assertThat(flyway.info().pending()).isEmpty();
    }

    /**
     * PostgreSQL evalúa los {@code CHECK} antes de las claves foráneas: un estado válido con ids inexistentes falla por
     * la clave foránea (la restricción del estado lo dejó pasar) y uno desconocido falla por la restricción del estado.
     */
    @Test
    void applicationStatusConstraintAcceptsClosedAndRejectsUnknownValues() {
        String insert = "insert into job_applications (applicant_id, applied_at, offer_id, version, status) "
                + "values (-1, now(), -1, 0, ?)";

        assertThatThrownBy(() -> jdbc.update(insert, "CLOSED"))
                .hasMessageNotContaining("job_applications_status_check")
                .hasMessageContaining("foreign key");
        assertThatThrownBy(() -> jdbc.update(insert, "BOGUS")).hasMessageContaining("job_applications_status_check");
    }

    @Test
    void contactRevealsTableHasItsForeignKeysAndLookupIndex() {
        assertThat(jdbc.queryForList("""
                select ccu.table_name from information_schema.table_constraints tc
                join information_schema.constraint_column_usage ccu on ccu.constraint_name = tc.constraint_name
                where tc.table_name = 'offer_contact_reveals' and tc.constraint_type = 'FOREIGN KEY'""", String.class))
                .containsExactlyInAnyOrder("job_offers", "user_accounts");
        assertThat(jdbc.queryForList(
                "select indexdef from pg_indexes where indexname = 'idx_offer_contact_reveals_viewer_revealed_at'",
                String.class)).singleElement().asString().contains("(viewer_id, revealed_at)");
    }
}
