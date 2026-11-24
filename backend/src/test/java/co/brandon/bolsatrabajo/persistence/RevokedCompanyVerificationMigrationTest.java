package co.brandon.bolsatrabajo.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * {@code V10} admite el estado {@code REVOKED} de la verificación de empresa: antes de ella la base lo rechaza y
 * después lo acepta, sin tocar las filas que ya había. Usa su propia base para detenerse en {@code V9} antes de migrar.
 */
@Testcontainers(disabledWithoutDocker = true)
class RevokedCompanyVerificationMigrationTest {

    @Test
    void revokedIsRejectedBeforeV10AndAcceptedAfterwardsKeepingExistingRows() throws SQLException {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")) {
            postgres.start();
            Flyway.configure()
                    .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .target("9").load().migrate();

            try (Connection connection = DriverManager.getConnection(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
                long verified = verification(connection, 1, "VERIFIED");
                assertThatThrownBy(() -> verification(connection, 2, "REVOKED"))
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("company_verifications_status_check");

                Flyway.configure()
                        .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                        .load().migrate();

                long revoked = verification(connection, 3, "REVOKED");
                assertThat(status(connection, revoked)).isEqualTo("REVOKED");
                assertThat(status(connection, verified)).isEqualTo("VERIFIED");
                assertThatThrownBy(() -> verification(connection, 4, "OTRO"))
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("company_verifications_status_check");
            }
        }
    }

    private static long verification(Connection connection, long accountId, String status) throws SQLException {
        connection.createStatement().executeUpdate(
                "insert into user_accounts (phone_verified, created_at, id, updated_at, phone, status, password_hash, "
                        + "full_name) overriding system value values (true, now(), " + accountId
                        + ", now(), '+57300000000" + accountId + "', 'ACTIVE', 'hash', 'Cuenta " + accountId + "')");
        try (var result = connection.createStatement().executeQuery(
                "insert into company_verifications (account_id, submitted_at, status, tax_id, check_digit, company_name) values ("
                        + accountId + ", now(), '" + status + "', '900123456', '7', 'Ferretería') returning id")) {
            assertThat(result.next()).isTrue();
            return result.getLong(1);
        }
    }

    private static String status(Connection connection, long id) throws SQLException {
        try (var result = connection.createStatement()
                .executeQuery("select status from company_verifications where id = " + id)) {
            assertThat(result.next()).isTrue();
            return result.getString(1);
        }
    }
}
