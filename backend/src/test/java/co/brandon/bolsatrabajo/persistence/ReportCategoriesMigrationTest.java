package co.brandon.bolsatrabajo.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * {@code V9} reasigna la categoría de cada reporte según su tipo de objetivo sin tocar nada más y deja un
 * {@code CHECK} que solo admite las categorías nuevas. Usa su propia base para detenerse en {@code V8} antes de
 * migrar.
 */
@Testcontainers(disabledWithoutDocker = true)
class ReportCategoriesMigrationTest {
    private static final String[] OLD = {"FRAUD", "SPAM", "MISLEADING", "ABUSIVE", "ILLEGAL", "PRIVACY", "OTHER"};
    private static final String[] AS_OFFER = {"SCAM", "SPAM", "FALSE_INFORMATION", "INAPPROPRIATE_CONTENT", "ILLEGAL",
            "PRIVACY", "OTHER"};
    private static final String[] AS_USER = {"SCAM_ATTEMPT", "SUSPICIOUS_BEHAVIOR", "SUSPICIOUS_BEHAVIOR",
            "HARASSMENT", "OTHER", "PRIVACY", "OTHER"};

    @Test
    void everyOldCategoryBecomesTheEquivalentOneForItsTargetType() throws SQLException {
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")) {
            postgres.start();
            Flyway.configure()
                    .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                    .target("8").load().migrate();

            try (Connection connection = DriverManager.getConnection(
                    postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
                account(connection, 1);
                account(connection, 2);
                List<Long> offerReports = new ArrayList<>();
                List<Long> userReports = new ArrayList<>();
                Map<Long, String> snapshot = new LinkedHashMap<>();
                for (int index = 0; index < OLD.length; index++) {
                    offerReports.add(report(connection, "OFFER", 100 + index, OLD[index], "OPEN"));
                    userReports.add(report(connection, "USER", 200 + index, OLD[index], "RESOLVED"));
                }
                for (long id : offerReports) snapshot.put(id, untouchedColumns(connection, id));
                for (long id : userReports) snapshot.put(id, untouchedColumns(connection, id));

                Flyway.configure()
                        .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                        .load().migrate();

                for (int index = 0; index < OLD.length; index++) {
                    assertThat(category(connection, offerReports.get(index))).as("OFFER " + OLD[index])
                            .isEqualTo(AS_OFFER[index]);
                    assertThat(category(connection, userReports.get(index))).as("USER " + OLD[index])
                            .isEqualTo(AS_USER[index]);
                }
                assertThat(count(connection)).isEqualTo(OLD.length * 2L);
                snapshot.forEach((id, before) -> assertThat(untouchedColumnsUnchecked(connection, id)).isEqualTo(before));
                assertThatThrownBy(() -> report(connection, "OFFER", 999, "FRAUD", "OPEN"))
                        .hasMessageContaining("moderation_reports_category_check");
                assertThatThrownBy(() -> report(connection, "OFFER", 998, "MISLEADING", "OPEN"))
                        .hasMessageContaining("moderation_reports_category_check");
                report(connection, "USER", 997, "IMPERSONATION", "OPEN");
            }
        }
    }

    private static void account(Connection connection, long id) throws SQLException {
        connection.createStatement().executeUpdate(
                "insert into user_accounts (phone_verified, created_at, id, updated_at, phone, status, password_hash, "
                        + "full_name) overriding system value values (true, now(), " + id + ", now(), '+57300000000"
                        + id + "', 'ACTIVE', 'hash', 'Cuenta " + id + "')");
    }

    private static long report(Connection connection, String targetType, long targetId, String category,
            String status) throws SQLException {
        String key = status.equals("OPEN") ? "'" + targetType + ":" + targetId + ":1'" : "null";
        try (var result = connection.createStatement().executeQuery(
                "insert into moderation_reports (created_at, reporter_id, target_id, version, status, target_type, "
                        + "category, current_deduplication_key, explanation) values (now(), 1, " + targetId
                        + ", 0, '" + status + "', '" + targetType + "', '" + category + "', " + key
                        + ", 'Explicación " + category + "') returning id")) {
            assertThat(result.next()).isTrue();
            return result.getLong(1);
        }
    }

    private static String category(Connection connection, long id) throws SQLException {
        return single(connection, "select category from moderation_reports where id = " + id);
    }

    private static String untouchedColumns(Connection connection, long id) throws SQLException {
        return single(connection, "select status || '|' || target_type || '|' || target_id || '|' || "
                + "coalesce(current_deduplication_key, '-') || '|' || explanation || '|' || created_at "
                + "from moderation_reports where id = " + id);
    }

    private static String untouchedColumnsUnchecked(Connection connection, long id) {
        try {
            return untouchedColumns(connection, id);
        } catch (SQLException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static long count(Connection connection) throws SQLException {
        return Long.parseLong(single(connection, "select count(*) from moderation_reports"));
    }

    private static String single(Connection connection, String sql) throws SQLException {
        try (var result = connection.createStatement().executeQuery(sql)) {
            assertThat(result.next()).isTrue();
            return result.getString(1);
        }
    }
}
