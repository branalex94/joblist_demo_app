package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;

class UserAccountTest {
    @Test
    void phoneVerificationActivatesTheAccountAndProfileUpdateKeepsProtectedFields() {
        Instant created = Instant.parse("2026-10-20T12:00:00Z");
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "password-hash", created);

        account.verifyPhone(created.plusSeconds(60));
        account.updateProfile("Ana María Torres", created.plusSeconds(120));

        assertThat(account.getFullName()).isEqualTo("Ana María Torres");
        assertThat(account.getPhone()).isEqualTo("+573001234567");
        assertThat(account.getPasswordHash()).isEqualTo("password-hash");
        assertThat(account.isPhoneVerified()).isTrue();
        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(account.getUpdatedAt()).isEqualTo(created.plusSeconds(120));
    }

    @Test
    void onlyAnAccountWithTheEmployerRoleIsAnEmployer() {
        Instant now = Instant.parse("2026-10-20T12:00:00Z");
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", now);
        assertThat(account.isEmployer()).isFalse();

        account.grantRole(AccountRole.EMPLOYER, now);
        assertThat(account.isEmployer()).isTrue();

        account.revokeRole(AccountRole.EMPLOYER, now);
        assertThat(account.isEmployer()).isFalse();
    }

    @Test
    void temporarySuspensionRestoresOnlyAfterItsDeadline() {
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", start);
        account.verifyPhone(start);
        account.suspend(start, start.plusSeconds(60), "Review");

        assertThat(account.restoreExpiredSuspension(start.plusSeconds(59))).isFalse();
        assertThat(account.restoreExpiredSuspension(start.plusSeconds(60))).isTrue();
        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(account.getSuspensionReason()).isNull();
    }
}
