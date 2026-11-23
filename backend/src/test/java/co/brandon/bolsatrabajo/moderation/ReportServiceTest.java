package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import co.brandon.bolsatrabajo.common.error.ApiErrorAssertions;
import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.moderation.application.ReportService;
import co.brandon.bolsatrabajo.moderation.domain.ReportCategory;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.dto.CreateReportRequest;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationReportRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ReportQueueRow;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationNoticeRepository;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ReportStatus;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    @Mock private ModerationReportRepository reports;
    @Mock private UserAccountRepository accounts;
    @Mock private JobOfferRepository offers;
    @Mock private ModerationActionRepository actions;
    @Mock private ModerationNoticeRepository notices;
    @Mock private RefreshTokenRepository sessions;
    private ReportService service;

    @BeforeEach
    void setUp() { service = new ReportService(reports, accounts, offers, Clock.fixed(NOW, ZoneOffset.UTC), actions, notices, sessions); }

    private static ReportQueueRow row(String type, long targetId, long count) {
        return new ReportQueueRow() {
            @Override public String getTargetType() { return type; }
            @Override public Long getTargetId() { return targetId; }
            @Override public Long getReportCount() { return count; }
        };
    }

    @Test
    void reviewQueueIsPagedByTheRepositoryAndMarksOnlyOffersAtTheThreshold() {
        var pageable = PageRequest.of(1, 3);
        when(reports.openQueue(pageable)).thenReturn(new PageImpl<>(List.of(
                row("OFFER", 5L, 10), row("OFFER", 6L, 9), row("USER", 7L, 40)), pageable, 8));

        var page = service.reviewQueue(pageable);

        assertThat(page.getTotalElements()).isEqualTo(8);
        assertThat(page.getTotalPages()).isEqualTo(3);
        assertThat(page.getNumber()).isEqualTo(1);
        assertThat(page.getContent()).extracting("targetType", "targetId", "reportCount", "reviewRequired")
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(ReportTargetType.OFFER, 5L, 10L, true),
                        org.assertj.core.groups.Tuple.tuple(ReportTargetType.OFFER, 6L, 9L, false),
                        org.assertj.core.groups.Tuple.tuple(ReportTargetType.USER, 7L, 40L, false));
    }

    @Test
    void tenDistinctReportersFlagAnOfferAndDuplicateReportsAreRejected() {
        JobOffer offer = offer();
        AtomicInteger openCount = new AtomicInteger();
        AtomicLong reportId = new AtomicLong();
        when(accounts.findById(any())).thenAnswer(invocation -> Optional.of(account((Long) invocation.getArgument(0))));
        when(offers.existsById(90L)).thenReturn(true);
        when(reports.existsByCurrentDeduplicationKey(anyString())).thenReturn(false);
        when(reports.save(any(ModerationReport.class))).thenAnswer(invocation -> {
            ModerationReport report = invocation.getArgument(0);
            ReflectionTestUtils.setField(report, "id", reportId.incrementAndGet());
            return report;
        });
        when(reports.countByTargetTypeAndTargetIdAndStatus(ReportTargetType.OFFER, 90L,
                co.brandon.bolsatrabajo.moderation.domain.ReportStatus.OPEN))
                .thenAnswer(invocation -> (long) openCount.incrementAndGet());
        when(offers.findById(90L)).thenReturn(Optional.of(offer));

        for (long id = 1; id <= 9; id++) {
            service.submit(Long.toString(id), report(90L));
            assertThat(offer.isFlaggedForReview()).isFalse();
        }
        var tenth = service.submit("10", report(90L));
        assertThat(tenth.id()).isEqualTo(10L);
        assertThat(offer.isFlaggedForReview()).isTrue();
        assertThat(java.util.Arrays.stream(tenth.getClass().getRecordComponents())
                .map(component -> component.getName()).toList()).doesNotContain("reporterId", "reporterPhone");

        when(accounts.findById(10L)).thenReturn(Optional.of(account(10L)));
        when(reports.existsByCurrentDeduplicationKey("OFFER:90:10")).thenReturn(true);
        assertThatThrownBy(() -> service.submit("10", report(90L)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_ALREADY_OPEN));
        verify(reports, org.mockito.Mockito.times(10)).save(any(ModerationReport.class));
    }

    @Test
    void rejectsReportsFromInactiveAccountsAndReportsOfMissingTargets() {
        UserAccount inactive = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        when(accounts.findById(11L)).thenReturn(Optional.of(inactive));
        assertThatThrownBy(() -> service.submit("11", report(90L)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFIED_ACCOUNT_REQUIRED));

        when(accounts.findById(11L)).thenReturn(Optional.of(account(11L)));
        when(offers.existsById(90L)).thenReturn(false);
        assertThatThrownBy(() -> service.submit("11", report(90L)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORTED_OFFER_NOT_FOUND));
        verify(reports, never()).save(any());
    }

    @Test
    void rejectsACategoryThatDoesNotBelongToTheTargetTypeBeforeLookingUpTheTarget() {
        when(accounts.findById(11L)).thenReturn(Optional.of(account(11L)));

        assertThatThrownBy(() -> service.submit("11", new CreateReportRequest(ReportTargetType.OFFER, 90L,
                ReportCategory.IMPERSONATION, null)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_CATEGORY_NOT_ALLOWED))
                .satisfies(e -> assertThat(((ApiException) e).details())
                        .containsExactly(new ApiErrorDetail("category", "REPORT_CATEGORY_NOT_ALLOWED",
                                ErrorCode.REPORT_CATEGORY_NOT_ALLOWED.defaultMessage())));
        assertThatThrownBy(() -> service.submit("11", new CreateReportRequest(ReportTargetType.USER, 90L,
                ReportCategory.ILLEGAL, "Contenido prohibido")))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_CATEGORY_NOT_ALLOWED));
        verify(offers, never()).existsById(any());
        verify(accounts, never()).findById(90L);
        verify(reports, never()).save(any());
    }

    @Test
    void otherRequiresAnExplanationWithTextForOffersAndUsers() {
        when(accounts.findById(11L)).thenReturn(Optional.of(account(11L)));

        for (ReportTargetType type : ReportTargetType.values()) {
            for (String explanation : new String[] {null, "", "   "}) {
                assertThatThrownBy(() -> service.submit("11", new CreateReportRequest(type, 90L,
                        ReportCategory.OTHER, explanation)))
                        .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_EXPLANATION_REQUIRED))
                        .satisfies(e -> assertThat(((ApiException) e).details())
                                .extracting(ApiErrorDetail::field).containsExactly("explanation"));
            }
        }
        verify(reports, never()).save(any());
    }

    @Test
    void otherWithAnExplanationIsStoredTrimmedAndOtherCategoriesDoNotNeedOne() {
        when(accounts.findById(11L)).thenReturn(Optional.of(account(11L)));
        when(offers.existsById(90L)).thenReturn(true);
        when(reports.save(any(ModerationReport.class))).thenAnswer(invocation -> {
            ModerationReport report = invocation.getArgument(0);
            ReflectionTestUtils.setField(report, "id", 1L);
            return report;
        });

        service.submit("11", new CreateReportRequest(ReportTargetType.OFFER, 90L, ReportCategory.OTHER,
                "  Pide dinero por adelantado  "));
        service.submit("11", new CreateReportRequest(ReportTargetType.OFFER, 90L, ReportCategory.SPAM, null));

        var saved = org.mockito.ArgumentCaptor.forClass(ModerationReport.class);
        verify(reports, org.mockito.Mockito.times(2)).save(saved.capture());
        assertThat(saved.getAllValues()).extracting(ModerationReport::getExplanation)
                .containsExactly("Pide dinero por adelantado", null);
    }

    @Test
    void fiveDistinctReportsAfterTemporarySuspensionPermanentlySuspendUserAndAuditCause() {
        long targetId = 90L;
        UserAccount target = account(targetId);
        Instant temporarySuspensionAt = NOW.minusSeconds(3600);
        when(accounts.findById(any())).thenAnswer(invocation -> {
            long id = (Long) invocation.getArgument(0);
            return Optional.of(id == targetId ? target : account(id));
        });
        when(reports.existsByCurrentDeduplicationKey(anyString())).thenReturn(false);
        when(reports.save(any(ModerationReport.class))).thenAnswer(invocation -> {
            ModerationReport report = invocation.getArgument(0);
            ReflectionTestUtils.setField(report, "id", 501L);
            return report;
        });
        when(reports.countByTargetTypeAndTargetIdAndStatus(ReportTargetType.USER, targetId, ReportStatus.OPEN))
                .thenReturn(1L);
        when(actions.findFirstByTargetTypeAndTargetIdAndActionAndSuspensionUntilIsNotNullOrderByCreatedAtDesc(
                "USER", "90", "SUSPENDED"))
                .thenReturn(Optional.of(new ModerationAction("7", "USER", "90", "SUSPENDED", "Temporal", temporarySuspensionAt, NOW.plusSeconds(600))));
        when(reports.countDistinctValidReportersSince(ReportTargetType.USER, targetId, temporarySuspensionAt))
                .thenReturn(5L);

        service.submit("1", userReport(targetId));

        assertThat(target.getStatus()).isEqualTo(co.brandon.bolsatrabajo.auth.domain.AccountStatus.SUSPENDED);
        assertThat(target.getSuspendedUntil()).isNull();
        assertThat(target.getSuspensionReason()).contains("cinco reportes válidos");
        verify(sessions).revokeAllBySubject("90");
        verify(actions).save(org.mockito.ArgumentMatchers.argThat((ModerationAction action) ->
                action.getAction().equals("SUSPENDED_PERMANENT") && action.getActorId().equals("SYSTEM")
                        && action.getReason().equals(target.getSuspensionReason())));
        verify(notices).save(org.mockito.ArgumentMatchers.argThat(notice ->
                notice.getAction().equals("SUSPENDED_PERMANENT") && notice.getReason().equals(target.getSuspensionReason())));
    }

    @Test
    void anAdministratorThatMeetsTheRepeatOffenderConditionIsNotSuspendedAndTheReportIsKept() {
        long targetId = 90L;
        UserAccount target = account(targetId);
        target.grantRole(co.brandon.bolsatrabajo.auth.domain.AccountRole.ADMIN, NOW);
        Instant temporarySuspensionAt = NOW.minusSeconds(3600);
        when(accounts.findById(any())).thenAnswer(invocation -> {
            long id = (Long) invocation.getArgument(0);
            return Optional.of(id == targetId ? target : account(id));
        });
        when(reports.existsByCurrentDeduplicationKey(anyString())).thenReturn(false);
        when(reports.save(any(ModerationReport.class))).thenAnswer(invocation -> {
            ModerationReport report = invocation.getArgument(0);
            ReflectionTestUtils.setField(report, "id", 502L);
            return report;
        });
        when(reports.countByTargetTypeAndTargetIdAndStatus(ReportTargetType.USER, targetId, ReportStatus.OPEN))
                .thenReturn(1L);
        when(actions.findFirstByTargetTypeAndTargetIdAndActionAndSuspensionUntilIsNotNullOrderByCreatedAtDesc(
                "USER", "90", "SUSPENDED"))
                .thenReturn(Optional.of(new ModerationAction("7", "USER", "90", "SUSPENDED", "Temporal", temporarySuspensionAt, NOW.plusSeconds(600))));
        // La condición se cumpliría: si la regla de protección faltara, la cuenta sería suspendida.
        org.mockito.Mockito.lenient().when(reports.countDistinctValidReportersSince(ReportTargetType.USER, targetId, temporarySuspensionAt))
                .thenReturn(5L);

        service.submit("1", userReport(targetId));

        assertThat(target.getStatus()).isEqualTo(co.brandon.bolsatrabajo.auth.domain.AccountStatus.ACTIVE);
        verify(reports).save(any(ModerationReport.class));
        verify(sessions, never()).revokeAllBySubject(anyString());
        verify(actions, never()).save(any(ModerationAction.class));
        verify(notices, never()).save(any());
    }

    private static CreateReportRequest report(long targetId) {
        return new CreateReportRequest(ReportTargetType.OFFER, targetId, ReportCategory.SCAM, "Información sospechosa");
    }

    private static CreateReportRequest userReport(long targetId) {
        return new CreateReportRequest(ReportTargetType.USER, targetId, ReportCategory.IMPERSONATION, "Suplantación confirmada");
    }

    private static UserAccount account(long id) {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        ReflectionTestUtils.setField(account, "id", id);
        account.verifyPhone(NOW);
        return account;
    }

    private static JobOffer offer() {
        JobOffer offer = new JobOffer(account(99L), new OfferCategory("Comercio", NOW), OfferType.JOB,
                "Auxiliar", "Descripción", "Atender clientes", "Puerto Asís", null, null, null, NOW);
        offer.activate(NOW);
        ReflectionTestUtils.setField(offer, "id", 90L);
        return offer;
    }
}
