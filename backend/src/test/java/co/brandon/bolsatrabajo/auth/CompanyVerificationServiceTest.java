package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import co.brandon.bolsatrabajo.common.error.ApiErrorAssertions;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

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

        var response = service.request("42", new CompanyVerificationRequest("Comercial del Valle", "900123456", "7"));

        assertThat(response.status()).isEqualTo(CompanyVerificationStatus.PENDING);
        assertThat(response.taxId()).isEqualTo("900123456");
        assertThat(response.checkDigit()).isEqualTo("7");
        assertThat(account.getRoles()).contains(AccountRole.USER).doesNotContain(AccountRole.EMPLOYER);
    }

    @Test
    void pendingQueueIsPagedByTheRepositoryAndMapsEachRequest() {
        Pageable pageable = PageRequest.of(1, 2);
        CompanyVerification verification = new CompanyVerification(activeAccount(42L), "Comercial del Valle",
                "900123456", "7", NOW);
        ReflectionTestUtils.setField(verification, "id", 7L);
        when(verifications.findAllByStatus(CompanyVerificationStatus.PENDING, pageable))
                .thenReturn(new PageImpl<>(List.of(verification), pageable, 3));

        var page = service.pendingReviewQueue(pageable);

        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getNumber()).isEqualTo(1);
        assertThat(page.getContent()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(7L);
            assertThat(item.status()).isEqualTo(CompanyVerificationStatus.PENDING);
            assertThat(item.requesterName()).isEqualTo("Ana Torres");
            assertThat(item.taxId()).isEqualTo("900123456");
            assertThat(item.checkDigit()).isEqualTo("7");
        });
    }

    @Test
    void resubmittingARejectedRequestStoresTheNewNumberAndCheckDigit() {
        UserAccount account = activeAccount(42L);
        CompanyVerification rejected = new CompanyVerification(account, "Comercial del Valle", "900123456", "7", NOW);
        ReflectionTestUtils.setField(rejected, "id", 7L);
        rejected.reject("1", "NIT no coincide", NOW);
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        when(verifications.findByAccount_Id(42L)).thenReturn(Optional.of(rejected));
        when(verifications.save(any(CompanyVerification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var response = service.request("42", new CompanyVerificationRequest("Comercial del Valle", "800654321", "2"));

        assertThat(response.status()).isEqualTo(CompanyVerificationStatus.PENDING);
        assertThat(response.taxId()).isEqualTo("800654321");
        assertThat(response.checkDigit()).isEqualTo("2");
    }

    @Test
    void theResponseCarriesTheRequesterNameButNoContactData() {
        assertThat(java.util.Arrays.stream(co.brandon.bolsatrabajo.auth.dto.CompanyVerificationResponse.class.getRecordComponents())
                .map(java.lang.reflect.RecordComponent::getName))
                .contains("requesterName")
                .doesNotContain("phone", "requesterPhone", "email");
    }

    @Test
    void onlyApprovedCompanyGetsEmployerRoleAndRejectedRequestNeedsAReason() {
        UserAccount account = activeAccount(42L);
        CompanyVerification verification = new CompanyVerification(account, "Comercial del Valle", "900123456", "7", NOW);
        ReflectionTestUtils.setField(verification, "id", 7L);
        when(verifications.findById(7L)).thenReturn(Optional.of(verification));

        assertThatThrownBy(() -> service.review(7, "1", new ReviewCompanyVerificationRequest(false, " ")))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REJECTION_REASON_REQUIRED));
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

        assertThatThrownBy(() -> service.request("42", new CompanyVerificationRequest("Comercial del Valle", "900123456", "7")))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFIED_ACCOUNT_REQUIRED));
    }

    private static UserAccount activeAccount(long id) {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        ReflectionTestUtils.setField(account, "id", id);
        account.verifyPhone(NOW);
        return account;
    }
}
