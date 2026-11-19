package co.brandon.bolsatrabajo.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * {@code V4} separa el identificador tributario en número y dígito de verificación: las filas que ya existían se
 * parten por el guion final (o por el último dígito si no hay guion). Usa su propia base para detenerse en
 * {@code V3} antes de migrar.
 */
@Testcontainers(disabledWithoutDocker = true)
class TaxIdCheckDigitMigrationTest {

    @Test
    void existingRowsAreSplitIntoNumberAndCheckDigit() throws SQLException {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")) {
            postgres.start();
            Flyway.configure()
                    .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .target("3").load().migrate();

            try (Connection connection = DriverManager.getConnection(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
                account(connection, 1);
                account(connection, 2);
                account(connection, 3);
                verification(connection, 1, "900123456-7");
                verification(connection, 2, "900.123.456-7");
                verification(connection, 3, "9001234567");

                Flyway.configure()
                        .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                        .load().migrate();

                assertThat(read(connection, 1)).containsExactly("900123456", "7");
                assertThat(read(connection, 2)).containsExactly("900123456", "7");
                assertThat(read(connection, 3)).containsExactly("900123456", "7");
            }
        }
    }

    private static void account(Connection connection, long id) throws SQLException {
        connection.createStatement().executeUpdate(
                "insert into user_accounts (phone_verified, created_at, id, updated_at, phone, status, password_hash, "
                        + "full_name) overriding system value values (true, now(), " + id + ", now(), '+57300000000"
                        + id + "', 'ACTIVE', 'hash', 'Cuenta " + id + "')");
    }

    private static void verification(Connection connection, long accountId, String taxId) throws SQLException {
        connection.createStatement().executeUpdate(
                "insert into company_verifications (account_id, submitted_at, status, tax_id, company_name) values ("
                        + accountId + ", now(), 'PENDING', '" + taxId + "', 'Empresa')");
    }

    private static String[] read(Connection connection, long accountId) throws SQLException {
        try (var statement = connection.prepareStatement(
                "select tax_id, check_digit from company_verifications where account_id = ?")) {
            statement.setLong(1, accountId);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                return new String[] {result.getString(1), result.getString(2)};
            }
        }
    }
}
