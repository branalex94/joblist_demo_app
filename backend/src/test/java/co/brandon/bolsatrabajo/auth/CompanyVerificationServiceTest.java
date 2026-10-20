package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import co.brandon.bolsatrabajo.auth.application.CompanyVerificationService;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerification;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationRequest;
import co.brandon.bolsatrabajo.auth.dto.ReviewCompanyVerificationRequest;
import co.brandon.bolsatrabajo.auth.persistence.CompanyVerificationRepository;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;

@ExtendWith(MockitoExtension.class)
class CompanyVerificationServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    @Mock private CompanyVerificationRepository verifications;
    @Mock private UserAccountRepository accounts;
    private CompanyVerificationService service;

    @BeforeEach
    void setUp() {
        service = new CompanyVerificationService(verifications, accounts, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void pendingCompanyRequestDoesNotGrantEmployerRole() {
        UserAccount account = activeAccount(42L);
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        when(verifications.findByAccount_Id(42L)).thenReturn(Optional.empty());
        when(verifications.save(any(CompanyVerification.class))).thenAnswer(invocation -> {
            CompanyVerification verification = invocation.getArgument(0);
            ReflectionTestUtils.setField(verification, "id", 7L);
            return verification;
        });

        var response = service.request("42", new CompanyVerificationRequest("Comercial del Valle", "900123456-7"));

        assertThat(response.status()).isEqualTo(CompanyVerificationStatus.PENDING);
        assertThat(account.getRoles()).contains(AccountRole.USER).doesNotContain(AccountRole.EMPLOYER);
    }

    @Test
    void onlyApprovedCompanyGetsEmployerRoleAndRejectedRequestNeedsAReason() {
        UserAccount account = activeAccount(42L);
        CompanyVerification verification = new CompanyVerification(account, "Comercial del Valle", "900123456-7", NOW);
        ReflectionTestUtils.setField(verification, "id", 7L);
        when(verifications.findById(7L)).thenReturn(Optional.of(verification));

        assertThatThrownBy(() -> service.review(7, "1", new ReviewCompanyVerificationRequest(false, " ")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode().value()).isEqualTo(HttpStatus.BAD_REQUEST.value()));
        assertThat(account.getRoles()).doesNotContain(AccountRole.EMPLOYER);

        var response = service.review(7, "1", new ReviewCompanyVerificationRequest(true, null));
        assertThat(response.status()).isEqualTo(CompanyVerificationStatus.VERIFIED);
        assertThat(response.reviewedBy()).isEqualTo("1");
        assertThat(account.getRoles()).contains(AccountRole.EMPLOYER);
        assertThat(account.getStatus()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void unverifiedPhoneCannotRequestCompanyPrivileges() {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        ReflectionTestUtils.setField(account, "id", 42L);
        when(accounts.findById(42L)).thenReturn(Optional.of(account));

        assertThatThrownBy(() -> service.request("42", new CompanyVerificationRequest("Comercial del Valle", "900123456-7")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> assertThat(error.getStatusCode().value()).isEqualTo(HttpStatus.FORBIDDEN.value()));
    }

    private static UserAccount activeAccount(long id) {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        ReflectionTestUtils.setField(account, "id", id);
        account.verifyPhone(NOW);
        return account;
    }
}
