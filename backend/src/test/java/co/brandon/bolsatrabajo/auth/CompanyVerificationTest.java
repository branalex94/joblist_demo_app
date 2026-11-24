package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.auth.domain.CompanyVerification;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;

class CompanyVerificationTest {
    private static final Instant SUBMITTED = Instant.parse("2026-11-20T10:00:00Z");
    private static final Instant APPROVED = Instant.parse("2026-11-21T10:00:00Z");
    private static final Instant REVOKED = Instant.parse("2026-11-22T10:00:00Z");

    private CompanyVerification pending() {
        return new CompanyVerification(null, "Ferretería", "900123456", "7", SUBMITTED);
    }

    private CompanyVerification verified() {
        CompanyVerification verification = pending();
        verification.approve("1", "Documentos válidos", APPROVED);
        return verification;
    }

    @Test
    void aVerifiedCompanyIsRevokedWithTheReasonWhoAndWhen() {
        CompanyVerification verification = verified();

        verification.revoke("9", "NIT falso", REVOKED);

        assertThat(verification.getStatus()).isEqualTo(CompanyVerificationStatus.REVOKED);
        assertThat(verification.getReviewReason()).isEqualTo("NIT falso");
        assertThat(verification.getReviewedBy()).isEqualTo("9");
        assertThat(verification.getReviewedAt()).isEqualTo(REVOKED);
    }

    @Test
    void onlyAVerifiedCompanyCanBeRevoked() {
        CompanyVerification pending = pending();
        CompanyVerification rejected = pending();
        rejected.reject("1", "Falta información", APPROVED);
        CompanyVerification revoked = verified();
        revoked.revoke("9", "NIT falso", REVOKED);

        for (CompanyVerification verification : new CompanyVerification[] {pending, rejected, revoked}) {
            CompanyVerificationStatus before = verification.getStatus();

            assertThatThrownBy(() -> verification.revoke("9", "Otro", REVOKED))
                    .isInstanceOf(IllegalStateException.class);

            assertThat(verification.getStatus()).isEqualTo(before);
        }
    }

    @Test
    void aRevokedCompanyCanSubmitAgainAndStartsFromPendingWithoutTheOldDecision() {
        CompanyVerification verification = verified();
        verification.revoke("9", "NIT falso", REVOKED);

        verification.resubmit("Ferretería Nueva", "900654321", "3", REVOKED.plusSeconds(60));

        assertThat(verification.getStatus()).isEqualTo(CompanyVerificationStatus.PENDING);
        assertThat(verification.getCompanyName()).isEqualTo("Ferretería Nueva");
        assertThat(verification.getReviewReason()).isNull();
        assertThat(verification.getReviewedBy()).isNull();
        assertThat(verification.getReviewedAt()).isNull();
    }
}
