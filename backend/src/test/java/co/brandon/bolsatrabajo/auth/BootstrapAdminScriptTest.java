package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.utility.MountableFile;

import co.brandon.bolsatrabajo.PostgresIntegrationTest;
import co.brandon.bolsatrabajo.auth.application.AccountAuthService;
import co.brandon.bolsatrabajo.auth.application.TokenSessionService;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.ConfirmPasswordRecoveryRequest;
import co.brandon.bolsatrabajo.auth.dto.LoginRequest;
import co.brandon.bolsatrabajo.auth.dto.TokenPair;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.security.JwtService;

/**
 * Ejecuta {@code ops/sql/bootstrap-admin.sql} con {@code psql} dentro del contenedor, sobre el esquema real
 * que crea Flyway, y comprueba el resultado con la propia aplicación. Los datos se confirman fuera de la
 * transacción de la prueba (el script corre en otra conexión), así que cada prueba borra lo que crea.
 */
@ExtendWith(OutputCaptureExtension.class)
class BootstrapAdminScriptTest extends PostgresIntegrationTest {
    private static final String SCRIPT_IN_CONTAINER = "/tmp/bootstrap-admin.sql";
    private static final Instant NOW = Instant.parse("2026-11-14T12:00:00Z");
    private static final String KNOWN_PASSWORD = "clave-correcta-123";
    private static final String UNUSABLE_HASH = "!UNUSABLE";

    @Autowired private UserAccountRepository accounts;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TokenSessionService sessions;
    @Autowired private AccountAuthService auth;
    @Autowired private JwtService jwt;

    private final List<String> phones = new ArrayList<>();

    @BeforeAll
    static void copyScriptIntoContainer() {
        Path script = Path.of("..", "ops", "sql", "bootstrap-admin.sql").toAbsolutePath().normalize();
        POSTGRES.copyFileToContainer(MountableFile.forHostPath(script), SCRIPT_IN_CONTAINER);
    }

    @AfterEach
    void cleanUp() {
        for (String phone : phones) {
            List<Long> ids = jdbc.queryForList("select id from user_accounts where phone = ?", Long.class, phone);
            for (Long id : ids) {
                jdbc.update("delete from moderation_notices where recipient_id = ?", id);
                jdbc.update("delete from moderation_actions where target_type = 'USER' and target_id = ?", String.valueOf(id));
                jdbc.update("delete from refresh_tokens where subject = ?", String.valueOf(id));
                jdbc.update("delete from account_roles where account_id = ?", id);
                jdbc.update("delete from user_accounts where id = ?", id);
            }
            jdbc.update("delete from verification_codes where phone = ?", phone);
        }
        phones.clear();
    }

    // ---- create -----------------------------------------------------------------------------------------

    @Test
    void createMakesAnActiveVerifiedAdministratorWithAnUnusablePasswordAndAuditsIt() throws Exception {
        String phone = phone("01");

        ExecResult result = apply("create", phone, "Ana Torres");

        assertThat(result.getExitCode()).as(output(result)).isZero();
        assertThat(roles(phone)).containsExactlyInAnyOrder("USER", "ADMIN");
        assertThat(column(phone, "status")).isEqualTo("ACTIVE");
        assertThat(column(phone, "phone_verified")).isEqualTo("true");
        assertThat(column(phone, "password_hash")).isEqualTo(UNUSABLE_HASH);
        assertThat(column(phone, "full_name")).isEqualTo("Ana Torres");
        assertThat(column(phone, "terms_accepted_at")).isNull();
        assertThat(audit(phone)).containsExactly("SYSTEM_BOOTSTRAP:ADMIN_CREATED");
    }

    @Test
    void createIsRepeatableAndDoesNotDuplicateTheAccountOrTheAudit() throws Exception {
        String phone = phone("02");

        apply("create", phone, "Ana Torres");
        ExecResult second = apply("create", phone, "Ana Torres");

        assertThat(second.getExitCode()).as(output(second)).isZero();
        assertThat(output(second)).contains("ya es administradora");
        assertThat(jdbc.queryForObject("select count(*) from user_accounts where phone = ?", Integer.class, phone)).isEqualTo(1);
        assertThat(audit(phone)).hasSize(1);
    }

    @Test
    void createOnACommonAccountIsRejectedAndLeavesItUntouched() throws Exception {
        String phone = phone("03");
        regularAccount(phone);

        ExecResult result = apply("create", phone, "Otro Nombre");

        assertThat(result.getExitCode()).isNotZero();
        assertThat(output(result)).contains("mode=promote");
        assertThat(roles(phone)).containsExactly("USER");
        assertThat(column(phone, "full_name")).isEqualTo("Persona Común");
        assertThat(audit(phone)).isEmpty();
    }

    // ---- promote ----------------------------------------------------------------------------------------

    @Test
    void promoteAddsAdminKeepingPasswordStatusAndSessions() throws Exception {
        String phone = phone("04");
        regularAccount(phone);
        String hashBefore = column(phone, "password_hash");
        TokenPair session = sessions.login(String.valueOf(id(phone)), List.of("USER"));

        ExecResult result = apply("promote", phone, null);

        assertThat(result.getExitCode()).as(output(result)).isZero();
        assertThat(roles(phone)).containsExactlyInAnyOrder("USER", "ADMIN");
        assertThat(column(phone, "password_hash")).isEqualTo(hashBefore);
        assertThat(column(phone, "status")).isEqualTo("ACTIVE");
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where subject = ? and revoked = false",
                Integer.class, String.valueOf(id(phone)))).isEqualTo(1);
        assertThat(session.refreshToken()).isNotBlank();
        assertThat(audit(phone)).containsExactly("SYSTEM_BOOTSTRAP:ADMIN_PROMOTED");
    }

    @Test
    void promoteOfAnUnknownPhoneIsRejectedWithoutCreatingAnything() throws Exception {
        String phone = phone("05");

        ExecResult result = apply("promote", phone, null);

        assertThat(result.getExitCode()).isNotZero();
        assertThat(jdbc.queryForObject("select count(*) from user_accounts where phone = ?", Integer.class, phone)).isZero();
    }

    // ---- recover ----------------------------------------------------------------------------------------

    @Test
    void recoverReactivatesInvalidatesThePasswordAndRevokesSessions() throws Exception {
        String phone = phone("06");
        apply("create", phone, "Ana Torres");
        long id = id(phone);
        jdbc.update("update user_accounts set status = 'SUSPENDED', suspension_reason = 'Prueba', password_hash = ? where id = ?",
                passwordEncoder.encode(KNOWN_PASSWORD), id);
        sessions.login(String.valueOf(id), List.of("USER", "ADMIN"));

        ExecResult result = apply("recover", phone, null);

        assertThat(result.getExitCode()).as(output(result)).isZero();
        assertThat(column(phone, "status")).isEqualTo("ACTIVE");
        assertThat(column(phone, "suspension_reason")).isNull();
        assertThat(column(phone, "password_hash")).isEqualTo(UNUSABLE_HASH);
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where subject = ? and revoked = false",
                Integer.class, String.valueOf(id))).isZero();
        assertThat(audit(phone)).containsExactly("SYSTEM_BOOTSTRAP:ADMIN_CREATED", "SYSTEM_BOOTSTRAP:ADMIN_RECOVERED");
        assertThatThrownBy(() -> auth.login(new LoginRequest(phone, KNOWN_PASSWORD))).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void recoverOfAnUnknownPhoneIsRejectedWithoutCreatingAnything() throws Exception {
        String phone = phone("07");

        ExecResult result = apply("recover", phone, null);

        assertThat(result.getExitCode()).isNotZero();
        assertThat(jdbc.queryForObject("select count(*) from user_accounts where phone = ?", Integer.class, phone)).isZero();
    }

    // ---- block ------------------------------------------------------------------------------------------

    @Test
    void blockSuspendsRemovesAdminKeepsOtherRolesAndWorksForTheOnlyAdministrator() throws Exception {
        String phone = phone("08");
        apply("create", phone, "Ana Torres");
        long id = id(phone);
        jdbc.update("update user_accounts set password_hash = ? where id = ?", passwordEncoder.encode(KNOWN_PASSWORD), id);
        jdbc.update("insert into account_roles (account_id, role) values (?, 'EMPLOYER')", id);
        sessions.login(String.valueOf(id), List.of("USER", "ADMIN", "EMPLOYER"));
        assertThat(jdbc.queryForObject("select count(*) from account_roles r join user_accounts u on u.id = r.account_id "
                + "where r.role = 'ADMIN' and u.status = 'ACTIVE'", Integer.class))
                .as("la prueba necesita que esta sea la única cuenta administradora activa").isEqualTo(1);

        ExecResult result = apply("block", phone, null);

        assertThat(result.getExitCode()).as(output(result)).isZero();
        assertThat(column(phone, "status")).isEqualTo("SUSPENDED");
        assertThat(column(phone, "suspended_until")).isNull();
        assertThat(roles(phone)).containsExactlyInAnyOrder("USER", "EMPLOYER");
        assertThat(jdbc.queryForObject("select count(*) from refresh_tokens where subject = ? and revoked = false",
                Integer.class, String.valueOf(id))).isZero();
        assertThat(audit(phone)).contains("SYSTEM_BOOTSTRAP:ADMIN_BLOCKED");
        assertThatThrownBy(() -> auth.login(new LoginRequest(phone, KNOWN_PASSWORD)))
                .isInstanceOfSatisfying(ResponseStatusException.class, ex -> assertThat(ex.getStatusCode().value()).isEqualTo(401));

        ExecResult restored = apply("recover", phone, null);

        assertThat(restored.getExitCode()).as(output(restored)).isZero();
        assertThat(column(phone, "status")).isEqualTo("ACTIVE");
        assertThat(roles(phone)).contains("ADMIN");
    }

    @Test
    void blockOfANonAdministratorIsRejectedAndLeavesItUntouched() throws Exception {
        String phone = phone("09");
        regularAccount(phone);

        ExecResult result = apply("block", phone, null);

        assertThat(result.getExitCode()).isNotZero();
        assertThat(column(phone, "status")).isEqualTo("ACTIVE");
        assertThat(audit(phone)).isEmpty();
    }

    // ---- seguridad de la operación ----------------------------------------------------------------------

    @Test
    void withoutConfirmationTheScriptShowsTheChangeAndStoresNothing() throws Exception {
        String phone = phone("10");

        ExecResult result = run(List.of("mode=create", "phone=" + phone, "full_name=Ana Torres"));

        assertThat(result.getExitCode()).as(output(result)).isZero();
        assertThat(output(result)).contains("VISTA PREVIA").contains("ADMIN,USER");
        assertThat(jdbc.queryForObject("select count(*) from user_accounts where phone = ?", Integer.class, phone)).isZero();
    }

    @Test
    void invalidParametersAreRejectedWithoutChangingAnything() throws Exception {
        String phone = phone("11");

        ExecResult unknownMode = apply("destroy", phone, "Ana Torres");
        ExecResult badPhone = apply("create", "abc", "Ana Torres");
        ExecResult missingName = apply("create", phone, null);
        ExecResult missingMode = run(List.of("phone=" + phone, "apply=yes"));

        for (ExecResult result : List.of(unknownMode, badPhone, missingName, missingMode)) {
            assertThat(result.getExitCode()).as(output(result)).isNotZero();
        }
        assertThat(output(unknownMode)).contains("Modo inválido");
        assertThat(output(badPhone)).contains("Teléfono inválido");
        assertThat(output(missingName)).contains("full_name");
        assertThat(jdbc.queryForObject("select count(*) from user_accounts where phone = ?", Integer.class, phone)).isZero();
    }

    @Test
    void aFailureAfterTheAccountWasWrittenLeavesNoPartialChange() throws Exception {
        String phone = phone("12");
        jdbc.execute("alter table moderation_actions add constraint test_reject_bootstrap "
                + "check (actor_id <> 'SYSTEM_BOOTSTRAP') not valid");
        try {
            ExecResult result = apply("create", phone, "Ana Torres");

            assertThat(result.getExitCode()).isNotZero();
            assertThat(output(result)).contains("test_reject_bootstrap");
            assertThat(jdbc.queryForObject("select count(*) from user_accounts where phone = ?", Integer.class, phone)).isZero();
        } finally {
            jdbc.execute("alter table moderation_actions drop constraint test_reject_bootstrap");
        }
    }

    // ---- primer ingreso de punta a punta ----------------------------------------------------------------

    @Test
    void firstAccessGoesFromTheScriptThroughRecoveryToAnAdministratorSession(CapturedOutput console) throws Exception {
        String phone = phone("13");
        String newPassword = "mi-clave-nueva-123";
        apply("create", phone, "Ana Torres");

        assertThatThrownBy(() -> auth.login(new LoginRequest(phone, "cualquier-clave-123")))
                .isInstanceOfSatisfying(ResponseStatusException.class, ex -> assertThat(ex.getStatusCode().value()).isEqualTo(401));
        assertThatThrownBy(() -> auth.login(new LoginRequest(phone, UNUSABLE_HASH)))
                .isInstanceOfSatisfying(ResponseStatusException.class, ex -> assertThat(ex.getStatusCode().value()).isEqualTo(401));

        auth.startPasswordRecovery(phone);
        String code = lastCodeFor(phone, console);
        auth.confirmPasswordRecovery(new ConfirmPasswordRecoveryRequest(phone, code, newPassword));

        TokenPair tokens = auth.login(new LoginRequest(phone, newPassword));
        assertThat(jwt.roles(tokens.accessToken())).contains("ADMIN");
        assertThat(accounts.findByPhone(phone).orElseThrow().getRoles()).contains(AccountRole.ADMIN);
    }

    // ---- utilidades -------------------------------------------------------------------------------------

    private String phone(String suffix) {
        String phone = "+57395000" + suffix;
        phones.add(phone);
        return phone;
    }

    private void regularAccount(String phone) {
        UserAccount account = new UserAccount("Persona Común", phone, passwordEncoder.encode(KNOWN_PASSWORD), NOW);
        account.verifyPhone(NOW);
        accounts.saveAndFlush(account);
    }

    private ExecResult apply(String mode, String phone, String fullName) throws Exception {
        List<String> variables = new ArrayList<>(List.of("mode=" + mode, "phone=" + phone, "apply=yes"));
        if (fullName != null) variables.add("full_name=" + fullName);
        return run(variables);
    }

    private ExecResult run(List<String> variables) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of("psql", "-X", "-q", "-U", POSTGRES.getUsername(),
                "-d", POSTGRES.getDatabaseName()));
        for (String variable : variables) {
            command.add("-v");
            command.add(variable);
        }
        command.add("-f");
        command.add(SCRIPT_IN_CONTAINER);
        return POSTGRES.execInContainer(command.toArray(String[]::new));
    }

    private static String output(ExecResult result) {
        return result.getStdout() + "\n" + result.getStderr();
    }

    private long id(String phone) {
        return jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone);
    }

    private String column(String phone, String column) {
        List<String> values = jdbc.query("select cast(" + column + " as text) from user_accounts where phone = ?",
                (rs, i) -> rs.getString(1), phone);
        return values.isEmpty() ? null : values.get(0);
    }

    private Set<String> roles(String phone) {
        return Set.copyOf(jdbc.queryForList("select r.role from account_roles r join user_accounts u on u.id = r.account_id "
                + "where u.phone = ?", String.class, phone));
    }

    private List<String> audit(String phone) {
        return jdbc.query("select a.actor_id || ':' || a.action from moderation_actions a join user_accounts u "
                + "on a.target_id = cast(u.id as text) where a.target_type = 'USER' and u.phone = ? order by a.id",
                (rs, i) -> rs.getString(1), phone);
    }

    private static String lastCodeFor(String phone, CapturedOutput console) {
        Matcher matcher = Pattern.compile("VERIFICATION_CODE phone=" + Pattern.quote(phone) + " code=(\\d{6})")
                .matcher(console.getAll());
        String code = null;
        while (matcher.find()) code = matcher.group(1);
        assertThat(code).as("código de recuperación en el log").isNotNull();
        return code;
    }
}
