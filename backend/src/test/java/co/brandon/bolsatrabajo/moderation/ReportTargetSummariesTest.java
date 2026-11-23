package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.moderation.application.ReportTargetSummaries;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportCategory;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import co.brandon.bolsatrabajo.moderation.dto.ReportTargetSummary;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@ExtendWith(MockitoExtension.class)
class ReportTargetSummariesTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    @Mock private JobOfferRepository offers;
    @Mock private UserAccountRepository accounts;
    private ReportTargetSummaries summaries;

    @BeforeEach
    void setUp() { summaries = new ReportTargetSummaries(offers, accounts); }

    @Test
    void aMixedPageNeedsOneQueryForOffersAndOneForAccounts() {
        UserAccount author = account(8L, "Dev Empresa");
        JobOffer offer = org.mockito.Mockito.mock(JobOffer.class);
        when(offer.getId()).thenReturn(27L);
        when(offer.getTitle()).thenReturn("Limpieza de hogares");
        when(offer.getStatus()).thenReturn(OfferStatus.ACTIVE);
        when(offer.getAuthor()).thenReturn(author);
        UserAccount reported = account(7L, "Dev Completo");
        when(offers.findAllByIdIn(anyCollection())).thenReturn(List.of(offer));
        when(accounts.findAllById(anyCollection())).thenReturn(List.of(reported));

        Map<Long, ReportTargetSummary> result = summaries.forReports(List.of(
                report(1L, ReportTargetType.OFFER, 27L), report(2L, ReportTargetType.OFFER, 27L),
                report(3L, ReportTargetType.USER, 7L), report(4L, ReportTargetType.USER, 7L)));

        assertThat(result.get(1L)).isEqualTo(new ReportTargetSummary("Limpieza de hogares", OfferStatus.ACTIVE, 8L,
                "Dev Empresa", AccountStatus.PENDING_VERIFICATION));
        assertThat(result.get(2L)).isEqualTo(result.get(1L));
        assertThat(result.get(3L)).isEqualTo(new ReportTargetSummary(null, null, 7L, "Dev Completo",
                AccountStatus.PENDING_VERIFICATION));
        verify(offers, times(1)).findAllByIdIn(anyCollection());
        verify(accounts, times(1)).findAllById(anyCollection());
    }

    @Test
    void doesNotQueryAnEmptyKindAndSkipsTargetsThatNoLongerExist() {
        when(accounts.findAllById(anyCollection())).thenReturn(List.of());

        Map<Long, ReportTargetSummary> result = summaries.forReports(List.of(report(9L, ReportTargetType.USER, 5L)));

        assertThat(result).isEmpty();
        verify(offers, never()).findAllByIdIn(anyCollection());
    }

    private static ModerationReport report(long id, ReportTargetType type, long targetId) {
        ModerationReport report = new ModerationReport(account(1L, "Reportante"), type, targetId,
                type == ReportTargetType.OFFER ? ReportCategory.SCAM : ReportCategory.HARASSMENT, null, NOW);
        ReflectionTestUtils.setField(report, "id", id);
        return report;
    }

    private static UserAccount account(long id, String name) {
        UserAccount account = new UserAccount(name, "+57300000000" + id, "hash", NOW);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }
}
