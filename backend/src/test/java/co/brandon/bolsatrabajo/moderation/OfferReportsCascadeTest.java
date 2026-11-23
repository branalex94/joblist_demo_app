package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.moderation.application.OfferReportsCascade;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportCategory;
import co.brandon.bolsatrabajo.moderation.domain.ReportStatus;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationNoticeRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationReportRepository;

@ExtendWith(MockitoExtension.class)
class OfferReportsCascadeTest {
    private static final Instant NOW = Instant.parse("2026-11-23T12:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(600);
    @Mock private ModerationReportRepository reports;
    @Mock private ModerationActionRepository actions;
    @Mock private ModerationNoticeRepository notices;
    private OfferReportsCascade cascade;

    @BeforeEach
    void setUp() { cascade = new OfferReportsCascade(reports, actions, notices); }

    private List<ModerationReport> openReports(int count) {
        List<ModerationReport> found = new ArrayList<>();
        for (int index = 1; index <= count; index++) {
            UserAccount reporter = new UserAccount("Persona " + index, "+57300000000" + index, "hash", NOW);
            ReflectionTestUtils.setField(reporter, "id", 100L + index);
            ModerationReport report = new ModerationReport(reporter, ReportTargetType.OFFER, 12L, ReportCategory.SPAM,
                    null, NOW);
            ReflectionTestUtils.setField(report, "id", (long) index);
            found.add(report);
        }
        when(reports.findAllByTargetTypeAndTargetIdAndStatusOrderByIdAsc(ReportTargetType.OFFER, 12L, ReportStatus.OPEN))
                .thenReturn(found);
        return found;
    }

    @Test
    void rejectingOrHidingResolvesEveryOpenReportAsValidWithTheReasonOfTheDecision() {
        for (String action : new String[] {"REJECT", "HIDE"}) {
            List<ModerationReport> found = openReports(3);

            cascade.apply("7", 12L, action, "Información falsa confirmada", LATER);

            for (ModerationReport report : found) {
                assertThat(report.getStatus()).as(action).isEqualTo(ReportStatus.RESOLVED);
                assertThat(report.getResolutionReason()).isEqualTo("Información falsa confirmada");
                assertThat(report.getReviewedBy()).isEqualTo("7");
                assertThat(report.getReviewedAt()).isEqualTo(LATER);
                assertThat(report.getCurrentDeduplicationKey()).isNull();
            }
        }
    }

    @Test
    void approvingOrRestoringDismissesEveryOpenReport() {
        for (String action : new String[] {"APPROVE", "RESTORE"}) {
            List<ModerationReport> found = openReports(2);

            cascade.apply("7", 12L, action, "Cumple las reglas", LATER);

            for (ModerationReport report : found) {
                assertThat(report.getStatus()).as(action).isEqualTo(ReportStatus.DISMISSED);
                assertThat(report.getResolutionReason()).isEqualTo("Cumple las reglas");
            }
        }
    }

    @Test
    void closingDismissesTheReportsWithAReasonThatSaysTheOfferWasClosed() {
        List<ModerationReport> found = openReports(2);

        cascade.apply("7", 12L, "CLOSE", "Vacante cubierta", LATER);

        for (ModerationReport report : found) {
            assertThat(report.getStatus()).isEqualTo(ReportStatus.DISMISSED);
            assertThat(report.getResolutionReason()).isEqualTo("La oferta se cerró. Vacante cubierta");
        }
    }

    @Test
    void eachReportIsAuditedAndItsReporterIsToldTheOutcomeWithTheSameReason() {
        List<ModerationReport> found = openReports(3);

        cascade.apply("7", 12L, "HIDE", "Información falsa", LATER);

        ArgumentCaptor<ModerationAction> recorded = ArgumentCaptor.forClass(ModerationAction.class);
        verify(actions, times(3)).save(recorded.capture());
        assertThat(recorded.getAllValues()).extracting(ModerationAction::getTargetType).containsOnly("REPORT");
        assertThat(recorded.getAllValues()).extracting(ModerationAction::getTargetId).containsExactly("1", "2", "3");
        assertThat(recorded.getAllValues()).extracting(ModerationAction::getAction).containsOnly("RESOLVE");
        assertThat(recorded.getAllValues()).extracting(ModerationAction::getActorId).containsOnly("7");
        assertThat(recorded.getAllValues()).extracting(ModerationAction::getReason).containsOnly("Información falsa");
        ArgumentCaptor<ModerationNotice> told = ArgumentCaptor.forClass(ModerationNotice.class);
        verify(notices, times(3)).save(told.capture());
        assertThat(told.getAllValues()).extracting(ModerationNotice::getRecipient)
                .containsExactlyElementsOf(found.stream().map(ModerationReport::getReporter).toList());
        assertThat(told.getAllValues()).extracting(ModerationNotice::getTargetType).containsOnly("REPORT");
        assertThat(told.getAllValues()).extracting(ModerationNotice::getAction).containsOnly("RESOLVE");
    }

    @Test
    void aDismissalIsRecordedAsDismissAndNotAsResolve() {
        openReports(1);

        cascade.apply("7", 12L, "APPROVE", "Cumple las reglas", LATER);

        ArgumentCaptor<ModerationAction> recorded = ArgumentCaptor.forClass(ModerationAction.class);
        verify(actions).save(recorded.capture());
        assertThat(recorded.getValue().getAction()).isEqualTo("DISMISS");
    }

    @Test
    void anOfferWithoutOpenReportsRecordsAndNotifiesNothing() {
        when(reports.findAllByTargetTypeAndTargetIdAndStatusOrderByIdAsc(eq(ReportTargetType.OFFER), eq(12L), any()))
                .thenReturn(List.of());

        cascade.apply("7", 12L, "HIDE", "Motivo", LATER);

        verify(actions, never()).save(any());
        verify(notices, never()).save(any());
    }

    @Test
    void anActionThatDoesNotDecideOnTheOfferDoesNotTouchTheReports() {
        cascade.apply("7", 12L, "SUSPEND", "Motivo", LATER);

        verifyNoInteractions(reports, actions, notices);
    }

    @Test
    void theClosingPrefixNeverOverflowsTheReasonColumn() {
        List<ModerationReport> found = openReports(1);

        cascade.apply("7", 12L, "CLOSE", "x".repeat(1000), LATER);

        assertThat(found.get(0).getResolutionReason()).hasSize(1000).startsWith("La oferta se cerró. ");
    }
}
