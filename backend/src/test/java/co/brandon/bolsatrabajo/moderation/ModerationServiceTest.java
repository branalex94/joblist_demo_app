package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
import co.brandon.bolsatrabajo.moderation.persistence.*;
import co.brandon.bolsatrabajo.offers.domain.*;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@ExtendWith(MockitoExtension.class)
class ModerationServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    @Mock private UserAccountRepository accounts;
    @Mock private JobOfferRepository offers;
    @Mock private ModerationReportRepository reports;
    @Mock private ModerationAppealRepository appeals;
    @Mock private ModerationActionRepository actions;
    @Mock private ModerationNoticeRepository notices;
    @Mock private RefreshTokenRepository sessions;
    private ModerationService service;

    @BeforeEach void setUp() {
        service = new ModerationService(accounts, offers, reports, appeals, actions, notices, sessions,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test void suspensionRevokesRefreshSessionsAndRecordsReasonForAuditAndNotice() {
        UserAccount account = mock(UserAccount.class);
        when(accounts.findById(55L)).thenReturn(Optional.of(account));

        service.suspendAccount("7", 55L, NOW.plusSeconds(3600), "Reporte confirmado");

        verify(account).suspend(NOW, NOW.plusSeconds(3600), "Reporte confirmado");
        verify(sessions).revokeAllBySubject("55");
        verify(actions).save(argThat((ModerationAction action) -> action.getActorId().equals("7")
                && action.getTargetId().equals("55") && action.getAction().equals("SUSPENDED")
                && action.getReason().equals("Reporte confirmado") && action.getCreatedAt().equals(NOW)));
        verify(notices).save(argThat((ModerationNotice notice) -> notice.getAction().equals("SUSPENDED")
                && notice.getReason().equals("Reporte confirmado")));
    }

    @Test void offerDecisionChangesVisibilityAndRecordsActorAndReason() {
        UserAccount author = mock(UserAccount.class);
        UserAccount moderator = mock(UserAccount.class);
        OfferCategory category = new OfferCategory("Construcción", NOW);
        JobOffer offer = new JobOffer(author, category, OfferType.JOB, "Albañil", "Descripción",
                "Responsabilidades", "Puerto Asís", new BigDecimal("100"), null, null, NOW);
        when(offers.findById(12L)).thenReturn(Optional.of(offer));

        service.moderateOffer("7", 12L, "REJECT", "Información insuficiente");

        assertThat(offer.getStatus()).isEqualTo(OfferStatus.REJECTED);
        assertThat(offer.getReviewReason()).isEqualTo("Información insuficiente");
        verify(actions).save(argThat((ModerationAction action) -> action.getActorId().equals("7")
                && action.getTargetType().equals("OFFER") && action.getTargetId().equals("12")
                && action.getReason().equals("Información insuficiente")));
        verify(notices).save(argThat((ModerationNotice notice) -> notice.getRecipient() == author
                && notice.getReason().equals("Información insuficiente")));
        verifyNoInteractions(sessions);
    }
}
