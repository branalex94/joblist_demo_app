package co.brandon.bolsatrabajo.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Timestamp;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * {@code V3} agrega {@code refresh_tokens.session_started_at}: las filas que ya existían toman su
 * {@code created_at} como inicio de sesión, y una fila insertada sin la columna (código anterior) recibe un
 * valor por defecto. Usa su propia base para poder detenerse en {@code V2} antes de migrar.
 */
@Testcontainers(disabledWithoutDocker = true)
class RefreshTokenSessionStartMigrationTest {
    private static final String CREATED_AT = "2026-10-01 08:00:00+00";

    @Test
    void existingRowsTakeTheirCreationInstantAndOldInsertsKeepWorking() throws SQLException {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")) {
            postgres.start();
            Flyway.configure()
                    .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .target("2").load().migrate();

            try (Connection connection = DriverManager.getConnection(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
                connection.createStatement().executeUpdate(
                        "insert into refresh_tokens (revoked, created_at, expires_at, token_hash, subject) values "
                                + "(false, '" + CREATED_AT + "', '2026-10-08 08:00:00+00', 'hash-before', '1')");

                Flyway.configure()
                        .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                        .load().migrate();

                Timestamp[] before = readTimes(connection, "hash-before");
                assertThat(before[1]).isEqualTo(before[0]);

                // Código anterior al cambio: inserta sin session_started_at.
                connection.createStatement().executeUpdate(
                        "insert into refresh_tokens (revoked, created_at, expires_at, token_hash, subject) values "
                                + "(false, now(), now() + interval '7 days', 'hash-after', '1')");
                assertThat(readTimes(connection, "hash-after")[1]).isNotNull();
            }
        }
    }

    private static Timestamp[] readTimes(Connection connection, String hash) throws SQLException {
        try (var statement = connection.prepareStatement(
                "select created_at, session_started_at from refresh_tokens where token_hash = ?")) {
            statement.setString(1, hash);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                return new Timestamp[] {result.getTimestamp(1), result.getTimestamp(2)};
            }
        }
    }
}
