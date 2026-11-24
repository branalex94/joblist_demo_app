package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerification;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.CompanyVerificationRepository;
import co.brandon.bolsatrabajo.common.error.ApiErrorAssertions;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.moderation.application.CompanyVerificationRevocationService;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationNoticeRepository;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@ExtendWith(MockitoExtension.class)
class CompanyVerificationRevocationServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-24T12:00:00Z");
    private static final String REASON = "El NIT resultó falso";

    @Mock private CompanyVerificationRepository verifications;
    @Mock private JobOfferRepository offers;
    @Mock private ModerationActionRepository actions;
    @Mock private ModerationNoticeRepository notices;
    private CompanyVerificationRevocationService service;
    private UserAccount account;

    @BeforeEach
    void setUp() {
        service = new CompanyVerificationRevocationService(verifications, offers, actions, notices,
                Clock.fixed(NOW, ZoneOffset.UTC));
        account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW.minusSeconds(86_400));
        ReflectionTestUtils.setField(account, "id", 42L);
        account.grantRole(AccountRole.EMPLOYER, NOW.minusSeconds(3600));
    }

    private CompanyVerification verification(CompanyVerificationStatus status) {
        CompanyVerification verification = new CompanyVerification(account, "Ferretería", "900123456", "7",
                NOW.minusSeconds(7200));
        if (status == CompanyVerificationStatus.VERIFIED || status == CompanyVerificationStatus.REVOKED) {
            verification.approve("1", null, NOW.minusSeconds(3600));
        }
        if (status == CompanyVerificationStatus.REVOKED) verification.revoke("1", "Antes", NOW.minusSeconds(60));
        if (status == CompanyVerificationStatus.REJECTED) verification.reject("1", "Falta", NOW.minusSeconds(3600));
        ReflectionTestUtils.setField(verification, "id", 7L);
        when(verifications.findByIdForUpdate(7L)).thenReturn(Optional.of(verification));
        return verification;
    }

    private JobOffer offer(long id, OfferStatus status) {
        JobOffer offer = new JobOffer(account, new OfferCategory("Comercio", NOW), OfferType.JOB, "Auxiliar",
                "Descripción", "Atender", "Puerto Asís", null, null, null, NOW.minusSeconds(3600));
        ReflectionTestUtils.setField(offer, "id", id);
        ReflectionTestUtils.setField(offer, "status", status);
        return offer;
    }

    @Test
    void revokingAVerifiedCompanyRevokesTheRoleInactivatesItsActiveJobOffersAndRecordsEverything() {
        CompanyVerification verification = verification(CompanyVerificationStatus.VERIFIED);
        JobOffer first = offer(11L, OfferStatus.ACTIVE);
        JobOffer second = offer(12L, OfferStatus.ACTIVE);
        when(offers.findAllByAuthor_IdAndTypeAndStatus(42L, OfferType.JOB, OfferStatus.ACTIVE))
                .thenReturn(List.of(first, second));

        var response = service.revoke("9", 7L, "  " + REASON + "  ");

        assertThat(response.status()).isEqualTo(CompanyVerificationStatus.REVOKED);
        assertThat(response.reviewReason()).isEqualTo(REASON);
        assertThat(response.reviewedBy()).isEqualTo("9");
        assertThat(response.reviewedAt()).isEqualTo(NOW);
        assertThat(verification.getStatus()).isEqualTo(CompanyVerificationStatus.REVOKED);
        assertThat(account.isEmployer()).isFalse();
        for (JobOffer offer : List.of(first, second)) {
            assertThat(offer.getStatus()).isEqualTo(OfferStatus.INACTIVE);
            assertThat(offer.getReviewReason()).isEqualTo(REASON);
        }
        ArgumentCaptor<ModerationAction> saved = ArgumentCaptor.forClass(ModerationAction.class);
        verify(actions, org.mockito.Mockito.times(3)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(ModerationAction::getAction)
                .containsExactlyInAnyOrder("INACTIVATED", "INACTIVATED", "COMPANY_VERIFICATION_REVOKED");
        assertThat(saved.getAllValues()).allSatisfy(action -> {
            assertThat(action.getActorId()).isEqualTo("9");
            assertThat(action.getReason()).isEqualTo(REASON);
            assertThat(action.getCreatedAt()).isEqualTo(NOW);
        });
        assertThat(saved.getAllValues()).filteredOn(action -> action.getAction().equals("COMPANY_VERIFICATION_REVOKED"))
                .singleElement().satisfies(action -> {
                    assertThat(action.getTargetType()).isEqualTo("USER");
                    assertThat(action.getTargetId()).isEqualTo("42");
                });
        assertThat(saved.getAllValues()).filteredOn(action -> action.getAction().equals("INACTIVATED"))
                .extracting(ModerationAction::getTargetId).containsExactlyInAnyOrder("11", "12");
        ArgumentCaptor<ModerationNotice> notice = ArgumentCaptor.forClass(ModerationNotice.class);
        verify(notices).save(notice.capture());
        assertThat(notice.getValue().getRecipient()).isSameAs(account);
        assertThat(notice.getValue().getTargetType()).isEqualTo("USER");
        assertThat(notice.getValue().getTargetId()).isEqualTo("42");
        assertThat(notice.getValue().getAction()).isEqualTo("COMPANY_VERIFICATION_REVOKED");
        assertThat(notice.getValue().getReason()).isEqualTo(REASON);
    }

    @Test
    void onlyTheOffersTheQueryReturnsAsActiveJobsChangeAndOthersAreNeverLookedAt() {
        verification(CompanyVerificationStatus.VERIFIED);
        JobOffer active = offer(11L, OfferStatus.ACTIVE);
        when(offers.findAllByAuthor_IdAndTypeAndStatus(42L, OfferType.JOB, OfferStatus.ACTIVE))
                .thenReturn(List.of(active));

        service.revoke("9", 7L, REASON);

        verify(offers).findAllByAuthor_IdAndTypeAndStatus(42L, OfferType.JOB, OfferStatus.ACTIVE);
        verify(actions, org.mockito.Mockito.times(2)).save(any(ModerationAction.class));
    }

    @Test
    void aCompanyWithoutActiveJobOffersIsStillRevokedWithoutOfferActions() {
        verification(CompanyVerificationStatus.VERIFIED);
        when(offers.findAllByAuthor_IdAndTypeAndStatus(42L, OfferType.JOB, OfferStatus.ACTIVE)).thenReturn(List.of());

        service.revoke("9", 7L, REASON);

        ArgumentCaptor<ModerationAction> saved = ArgumentCaptor.forClass(ModerationAction.class);
        verify(actions).save(saved.capture());
        assertThat(saved.getValue().getAction()).isEqualTo("COMPANY_VERIFICATION_REVOKED");
        verify(notices).save(any(ModerationNotice.class));
    }

    @Test
    void aVerificationThatIsNotCurrentIsRejectedWithoutTouchingAnything() {
        for (CompanyVerificationStatus status : List.of(CompanyVerificationStatus.PENDING,
                CompanyVerificationStatus.REJECTED, CompanyVerificationStatus.REVOKED)) {
            CompanyVerification verification = verification(status);
            CompanyVerificationStatus before = verification.getStatus();

            assertThatThrownBy(() -> service.revoke("9", 7L, REASON))
                    .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFICATION_NOT_REVOCABLE));

            assertThat(verification.getStatus()).isEqualTo(before);
        }
        assertThat(account.isEmployer()).isTrue();
        verifyNoInteractions(offers, actions, notices);
    }

    @Test
    void aMissingVerificationIsNotFound() {
        when(verifications.findByIdForUpdate(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.revoke("9", 99L, REASON))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFICATION_REQUEST_NOT_FOUND));

        verifyNoInteractions(offers, actions, notices);
    }

    @Test
    void aBlankReasonIsRejectedBeforeLookingAnythingUp() {
        for (String reason : new String[] {null, "", "   "}) {
            assertThatThrownBy(() -> service.revoke("9", 7L, reason))
                    .satisfies(ApiErrorAssertions.code(ErrorCode.REASON_REQUIRED));
        }

        verify(verifications, never()).findByIdForUpdate(any());
        verifyNoInteractions(offers, actions, notices);
    }

    @Test
    void theWriteLockedReadIsTheOneUsedSoConcurrentRevocationsSerialize() {
        verification(CompanyVerificationStatus.VERIFIED);
        when(offers.findAllByAuthor_IdAndTypeAndStatus(42L, OfferType.JOB, OfferStatus.ACTIVE)).thenReturn(List.of());

        service.revoke("9", 7L, REASON);

        verify(verifications).findByIdForUpdate(7L);
        verify(verifications, never()).findById(any());
    }
}
