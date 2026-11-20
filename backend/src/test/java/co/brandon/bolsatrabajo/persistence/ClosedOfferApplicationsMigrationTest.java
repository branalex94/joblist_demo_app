package co.brandon.bolsatrabajo.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * {@code V8} pasa a {@code CLOSED} las postulaciones abiertas de las ofertas que ya estaban cerradas y no toca las
 * que tienen un resultado ni las de ofertas que siguen activas. Usa su propia base para detenerse en {@code V7}
 * antes de migrar.
 */
@Testcontainers(disabledWithoutDocker = true)
class ClosedOfferApplicationsMigrationTest {

    @Test
    void onlyTheOpenApplicationsOfClosedOffersAreClosed() throws SQLException {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")) {
            postgres.start();
            Flyway.configure()
                    .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .target("7").load().migrate();

            try (Connection connection = DriverManager.getConnection(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
                long author = account(connection, 1);
                long category = category(connection);
                long closedOffer = offer(connection, author, category, "CLOSED");
                long activeOffer = offer(connection, author, category, "ACTIVE");

                Map<String, Long> onClosed = new LinkedHashMap<>();
                String[] statuses = {"SUBMITTED", "IN_REVIEW", "ACCEPTED", "REJECTED", "WITHDRAWN"};
                for (int index = 0; index < statuses.length; index++) {
                    long applicant = account(connection, 10 + index);
                    onClosed.put(statuses[index], application(connection, closedOffer, applicant, statuses[index]));
                }
                long onActive = application(connection, activeOffer, account(connection, 20), "SUBMITTED");

                Flyway.configure()
                        .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                        .load().migrate();

                assertThat(status(connection, onClosed.get("SUBMITTED"))).isEqualTo("CLOSED");
                assertThat(status(connection, onClosed.get("IN_REVIEW"))).isEqualTo("CLOSED");
                assertThat(status(connection, onClosed.get("ACCEPTED"))).isEqualTo("ACCEPTED");
                assertThat(status(connection, onClosed.get("REJECTED"))).isEqualTo("REJECTED");
                assertThat(status(connection, onClosed.get("WITHDRAWN"))).isEqualTo("WITHDRAWN");
                assertThat(status(connection, onActive)).isEqualTo("SUBMITTED");
            }
        }
    }

    private static long account(Connection connection, long id) throws SQLException {
        connection.createStatement().executeUpdate(
                "insert into user_accounts (phone_verified, created_at, id, updated_at, phone, status, password_hash, "
                        + "full_name) overriding system value values (true, now(), " + id + ", now(), '+57300000000"
                        + id + "', 'ACTIVE', 'hash', 'Cuenta " + id + "')");
        return id;
    }

    private static long category(Connection connection) throws SQLException {
        return insertReturningId(connection,
                "insert into offer_categories (active, created_at, name) values (true, now(), 'Categoría') returning id");
    }

    private static long offer(Connection connection, long author, long category, String status) throws SQLException {
        return insertReturningId(connection, "insert into job_offers (flagged_for_review, author_id, category_id, "
                + "created_at, updated_at, version, type, status, title, description, responsibilities, municipality) "
                + "values (false, " + author + ", " + category + ", now(), now(), 0, 'SERVICE', '" + status
                + "', 'Plomería', 'Descripción', 'Servicios', 'Puerto Asís') returning id");
    }

    private static long application(Connection connection, long offer, long applicant, String status)
            throws SQLException {
        return insertReturningId(connection, "insert into job_applications (applicant_id, applied_at, offer_id, "
                + "version, status) values (" + applicant + ", now(), " + offer + ", 0, '" + status + "') returning id");
    }

    private static long insertReturningId(Connection connection, String sql) throws SQLException {
        try (var result = connection.createStatement().executeQuery(sql)) {
            assertThat(result.next()).isTrue();
            return result.getLong(1);
        }
    }

    private static String status(Connection connection, long applicationId) throws SQLException {
        try (var result = connection.createStatement()
                .executeQuery("select status from job_applications where id = " + applicationId)) {
            assertThat(result.next()).isTrue();
            return result.getString(1);
        }
    }
}
