package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import co.brandon.bolsatrabajo.applications.application.ApplicationClosureService;
import co.brandon.bolsatrabajo.common.error.ApiErrorAssertions;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.moderation.application.AccountAdministrationService;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.moderation.application.OfferReportsCascade;
import co.brandon.bolsatrabajo.moderation.application.ReportTargetSummaries;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportAction;
import co.brandon.bolsatrabajo.moderation.domain.ReportCategory;
import co.brandon.bolsatrabajo.moderation.domain.ReportStatus;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import co.brandon.bolsatrabajo.moderation.persistence.*;
import co.brandon.bolsatrabajo.offers.domain.*;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@ExtendWith(MockitoExtension.class)
class ModerationServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    @Mock private UserAccountRepository accounts;
    @Mock private JobOfferRepository offers;
    @Mock private ApplicationClosureService applicationClosure;
    @Mock private ReportTargetSummaries targets;
    @Mock private OfferReportsCascade reportsCascade;
    @Mock private ModerationReportRepository reports;
    @Mock private ModerationAppealRepository appeals;
    @Mock private ModerationActionRepository actions;
    @Mock private ModerationNoticeRepository notices;
    @Mock private RefreshTokenRepository sessions;
    @Mock private AccountAdministrationService accountView;
    private ModerationService service;

    @BeforeEach void setUp() {
        service = new ModerationService(accounts, offers, reports, appeals, actions, notices, sessions,
                applicationClosure, targets, reportsCascade, accountView, Clock.fixed(NOW, ZoneOffset.UTC));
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

    @Test void suspendingANonAdministratorNeverLooksUpTheActorOrLocksAdministrators() {
        UserAccount account = account(55L, AccountStatus.ACTIVE, AccountRole.USER);
        when(accounts.findById(55L)).thenReturn(Optional.of(account));

        service.suspendAccount("7", 55L, null, "Reporte confirmado");

        verify(account).suspend(NOW, null, "Reporte confirmado");
        verify(accounts, never()).findWithRolesById(anyLong());
        verify(accounts, never()).findAllByRoleAndStatusForUpdate(any(), any());
    }

    @Test void aModeratorCannotSuspendAnAdministrator() {
        UserAccount target = account(55L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        UserAccount moderator = account(7L, AccountStatus.ACTIVE, AccountRole.MODERATOR);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        when(accounts.findWithRolesById(7L)).thenReturn(Optional.of(moderator));

        assertThatThrownBy(() -> service.suspendAccount("7", 55L, null, "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ADMIN_SUSPENSION_FORBIDDEN));

        verify(target, never()).suspend(any(), any(), any());
        verifyNoInteractions(sessions, actions, notices);
    }

    @Test void anActorThatCannotBeResolvedCannotSuspendAnAdministrator() {
        UserAccount target = account(55L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        when(accounts.findWithRolesById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.suspendAccount("99", 55L, null, "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ADMIN_SUSPENSION_FORBIDDEN));
        assertThatThrownBy(() -> service.suspendAccount("SYSTEM", 55L, null, "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ADMIN_SUSPENSION_FORBIDDEN));

        verify(target, never()).suspend(any(), any(), any());
    }

    @Test void anAdministratorCanSuspendAnotherAdministratorWhenOthersRemainActive() {
        UserAccount target = account(55L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        UserAccount actor = account(7L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        when(accounts.findWithRolesById(7L)).thenReturn(Optional.of(actor));
        when(accounts.findAllByRoleAndStatusForUpdate(AccountRole.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(actor, target));

        service.suspendAccount("7", 55L, null, "Cuenta comprometida");

        verify(target).suspend(NOW, null, "Cuenta comprometida");
        verify(sessions).revokeAllBySubject("55");
    }

    @Test void theLastActiveAdministratorCannotBeSuspended() {
        UserAccount target = account(55L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        when(accounts.findWithRolesById(55L)).thenReturn(Optional.of(target));
        when(accounts.findAllByRoleAndStatusForUpdate(AccountRole.ADMIN, AccountStatus.ACTIVE))
                .thenReturn(List.of(target));

        assertThatThrownBy(() -> service.suspendAccount("55", 55L, null, "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.LAST_ACTIVE_ADMIN));

        verify(target, never()).suspend(any(), any(), any());
        verifyNoInteractions(sessions, actions, notices);
    }

    @Test void suspendingAnAlreadySuspendedAdministratorDoesNotNeedTheLock() {
        UserAccount target = account(55L, AccountStatus.SUSPENDED, AccountRole.ADMIN);
        UserAccount actor = account(7L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        when(accounts.findWithRolesById(7L)).thenReturn(Optional.of(actor));

        service.suspendAccount("7", 55L, null, "Motivo");

        verify(target).suspend(NOW, null, "Motivo");
        verify(accounts, never()).findAllByRoleAndStatusForUpdate(any(), any());
    }

    // ---- resolver un reporte con acción sobre el objetivo ------------------------------------------------

    private static ModerationReport openReport(long id, ReportTargetType type, long targetId) {
        ModerationReport report = new ModerationReport(mock(UserAccount.class), type, targetId,
                type == ReportTargetType.OFFER ? ReportCategory.SCAM : ReportCategory.HARASSMENT, null, NOW);
        org.springframework.test.util.ReflectionTestUtils.setField(report, "id", id);
        return report;
    }

    @Test void resolvingWithHideResolvesTheReportAndHidesTheOfferWithOneReasonAndBothAudits() {
        JobOffer offer = offerInModeration(12L);
        offer.activate(NOW);
        ModerationReport report = openReport(5L, ReportTargetType.OFFER, 12L);
        when(reports.findById(5L)).thenReturn(Optional.of(report));

        service.resolveReport("7", 5L, "RESOLVE", "Información falsa confirmada", ReportAction.HIDE, null);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.RESOLVED);
        assertThat(offer.getStatus()).isEqualTo(OfferStatus.HIDDEN);
        assertThat(offer.getReviewReason()).isEqualTo("Información falsa confirmada");
        verify(actions).save(argThat((ModerationAction a) -> a.getTargetType().equals("OFFER")
                && a.getTargetId().equals("12") && a.getAction().equals("HIDE")
                && a.getReason().equals("Información falsa confirmada")));
        verify(actions).save(argThat((ModerationAction a) -> a.getTargetType().equals("REPORT")
                && a.getTargetId().equals("5") && a.getAction().equals("RESOLVE")
                && a.getReason().equals("Información falsa confirmada")));
        verify(notices).save(argThat((ModerationNotice n) -> n.getTargetType().equals("OFFER")
                && n.getAction().equals("HIDE")));
        verify(notices).save(argThat((ModerationNotice n) -> n.getTargetType().equals("REPORT")
                && n.getAction().equals("RESOLVE")));
        verify(applicationClosure, never()).closeOpenApplications(anyLong());
    }

    @Test void resolvingWithCloseAlsoClosesTheOpenApplications() {
        JobOffer offer = offerInModeration(12L);
        offer.activate(NOW);
        ModerationReport report = openReport(5L, ReportTargetType.OFFER, 12L);
        when(reports.findById(5L)).thenReturn(Optional.of(report));

        service.resolveReport("7", 5L, "RESOLVE", "Vacante cubierta", ReportAction.CLOSE, null);

        assertThat(offer.getStatus()).isEqualTo(OfferStatus.CLOSED);
        verify(applicationClosure).closeOpenApplications(12L);
    }

    @Test void resolvingWithRejectRejectsAnOfferThatIsPendingReview() {
        JobOffer offer = offerInModeration(12L);
        ModerationReport report = openReport(5L, ReportTargetType.OFFER, 12L);
        when(reports.findById(5L)).thenReturn(Optional.of(report));

        service.resolveReport("7", 5L, "RESOLVE", "No cumple las reglas", ReportAction.REJECT, null);

        assertThat(offer.getStatus()).isEqualTo(OfferStatus.REJECTED);
        assertThat(report.getStatus()).isEqualTo(ReportStatus.RESOLVED);
    }

    @Test void resolvingWithSuspendSuspendsTheReportedAccountTemporarilyOrPermanently() {
        UserAccount account = account(55L, AccountStatus.ACTIVE, AccountRole.USER);
        when(accounts.findById(55L)).thenReturn(Optional.of(account));
        ModerationReport stubbed6 = openReport(6L, ReportTargetType.USER, 55L);
        when(reports.findById(6L)).thenReturn(Optional.of(stubbed6));
        ModerationReport stubbed7 = openReport(7L, ReportTargetType.USER, 55L);
        when(reports.findById(7L)).thenReturn(Optional.of(stubbed7));

        service.resolveReport("7", 6L, "RESOLVE", "Acoso confirmado", ReportAction.SUSPEND, NOW.plusSeconds(3600));
        service.resolveReport("7", 7L, "RESOLVE", "Reincidente", ReportAction.SUSPEND, null);

        verify(account).suspend(NOW, NOW.plusSeconds(3600), "Acoso confirmado");
        verify(account).suspend(NOW, null, "Reincidente");
        verify(sessions, times(2)).revokeAllBySubject("55");
    }

    @Test void resolvingWithoutAnActionLeavesTheTargetAlone() {
        ModerationReport report = openReport(5L, ReportTargetType.OFFER, 12L);
        when(reports.findById(5L)).thenReturn(Optional.of(report));

        service.resolveReport("7", 5L, "RESOLVE", "Revisado", null, null);

        assertThat(report.getStatus()).isEqualTo(ReportStatus.RESOLVED);
        verifyNoInteractions(offers, sessions, applicationClosure);
        verify(actions, times(1)).save(any(ModerationAction.class));
    }

    @Test void anActionThatDoesNotMatchTheDecisionOrTheTargetIsRejectedBeforeAnythingChanges() {
        ModerationReport offerReport = openReport(5L, ReportTargetType.OFFER, 12L);
        ModerationReport userReport = openReport(6L, ReportTargetType.USER, 55L);
        when(reports.findById(5L)).thenReturn(Optional.of(offerReport));
        when(reports.findById(6L)).thenReturn(Optional.of(userReport));

        assertThatThrownBy(() -> service.resolveReport("7", 5L, "DISMISS", "Sin evidencia", ReportAction.HIDE, null))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_ACTION_NOT_ALLOWED));
        assertThatThrownBy(() -> service.resolveReport("7", 5L, "RESOLVE", "Motivo", ReportAction.SUSPEND, null))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_ACTION_NOT_ALLOWED));
        assertThatThrownBy(() -> service.resolveReport("7", 6L, "RESOLVE", "Motivo", ReportAction.HIDE, null))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_ACTION_NOT_ALLOWED));
        assertThatThrownBy(() -> service.resolveReport("7", 5L, "RESOLVE", "Motivo", ReportAction.HIDE, NOW.plusSeconds(60)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_ACTION_NOT_ALLOWED));
        assertThatThrownBy(() -> service.resolveReport("7", 5L, "RESOLVE", "Motivo", null, NOW.plusSeconds(60)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_ACTION_NOT_ALLOWED));

        assertThat(offerReport.getStatus()).isEqualTo(ReportStatus.OPEN);
        assertThat(userReport.getStatus()).isEqualTo(ReportStatus.OPEN);
        verifyNoInteractions(offers, sessions, actions, notices);
    }

    @Test void anActionThatCannotBeAppliedRecordsAndNotifiesNothing() {
        JobOffer offer = offerInModeration(12L);
        offer.moderate("CLOSE", "Cerrada antes", NOW);
        ModerationReport stubbed5 = openReport(5L, ReportTargetType.OFFER, 12L);
        when(reports.findById(5L)).thenReturn(Optional.of(stubbed5));

        assertThatThrownBy(() -> service.resolveReport("7", 5L, "RESOLVE", "Motivo", ReportAction.HIDE, null))
                .satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_STATE_INVALID));

        verifyNoInteractions(actions, notices, applicationClosure);
    }

    // ---- cascada de los reportes al decidir sobre una oferta ---------------------------------------------

    @Test void aValidDecisionOnAnOfferCascadesToItsReportsWithTheSameReason() {
        offerInModeration(12L);

        service.moderateOffer("7", 12L, "REJECT", "Información insuficiente");

        verify(reportsCascade).apply("7", 12L, "REJECT", "Información insuficiente", NOW);
    }

    @Test void aDecisionThatTheOfferCannotTakeDoesNotCascade() {
        JobOffer offer = offerInModeration(12L);
        offer.activate(NOW);

        assertThatThrownBy(() -> service.moderateOffer("7", 12L, "APPROVE", "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_STATE_INVALID));

        verifyNoInteractions(reportsCascade);
    }

    @Test void resolvingAReportWithAnActionCascadesOnceThroughTheOfferDecision() {
        JobOffer offer = offerInModeration(12L);
        offer.activate(NOW);
        ModerationReport chosen = openReport(5L, ReportTargetType.OFFER, 12L);
        when(reports.findById(5L)).thenReturn(Optional.of(chosen));

        service.resolveReport("7", 5L, "RESOLVE", "Información falsa", ReportAction.HIDE, null);

        verify(reportsCascade, times(1)).apply("7", 12L, "HIDE", "Información falsa", NOW);
    }

    @Test void resolvingOrDismissingAReportWithoutAnActionDoesNotDecideOnTheOffer() {
        ModerationReport resolved = openReport(5L, ReportTargetType.OFFER, 12L);
        ModerationReport dismissed = openReport(6L, ReportTargetType.OFFER, 12L);
        when(reports.findById(5L)).thenReturn(Optional.of(resolved));
        when(reports.findById(6L)).thenReturn(Optional.of(dismissed));

        service.resolveReport("7", 5L, "RESOLVE", "Revisado", null, null);
        service.resolveReport("7", 6L, "DISMISS", "Sin evidencia", null, null);

        verifyNoInteractions(reportsCascade);
    }

    @Test void suspendingAnAccountThroughAReportDoesNotCascade() {
        UserAccount account = account(55L, AccountStatus.ACTIVE, AccountRole.USER);
        when(accounts.findById(55L)).thenReturn(Optional.of(account));
        ModerationReport report = openReport(6L, ReportTargetType.USER, 55L);
        when(reports.findById(6L)).thenReturn(Optional.of(report));

        service.resolveReport("7", 6L, "RESOLVE", "Acoso", ReportAction.SUSPEND, null);

        verifyNoInteractions(reportsCascade);
    }

    @Test void aModeratorCannotSuspendAnAdministratorThroughAReport() {
        UserAccount target = account(55L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        UserAccount moderator = account(7L, AccountStatus.ACTIVE, AccountRole.MODERATOR);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        when(accounts.findWithRolesById(7L)).thenReturn(Optional.of(moderator));
        ModerationReport stubbed6 = openReport(6L, ReportTargetType.USER, 55L);
        when(reports.findById(6L)).thenReturn(Optional.of(stubbed6));

        assertThatThrownBy(() -> service.resolveReport("7", 6L, "RESOLVE", "Motivo", ReportAction.SUSPEND, null))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ADMIN_SUSPENSION_FORBIDDEN));

        verify(target, never()).suspend(any(), any(), any());
        verifyNoInteractions(sessions, actions, notices);
    }

    // ---- advertencias -------------------------------------------------------------------------------------

    /** El historial asigna el identificador al guardar; la prueba lo imita. */
    private void savedActionsGetIds() {
        when(actions.save(any(ModerationAction.class))).thenAnswer(invocation -> {
            ModerationAction saved = invocation.getArgument(0);
            org.springframework.test.util.ReflectionTestUtils.setField(saved, "id", 901L);
            return saved;
        });
    }

    @Test void warningAnAccountRecordsTheActionAndTheNoticeWithTheTrimmedReason() {
        UserAccount account = account(55L, AccountStatus.ACTIVE, AccountRole.USER);
        when(accounts.findById(55L)).thenReturn(Optional.of(account));
        savedActionsGetIds();

        var response = service.warnAccount("7", 55L, "  Lenguaje ofensivo en una oferta  ");

        verify(actions).save(argThat((ModerationAction action) -> action.getActorId().equals("7")
                && action.getTargetType().equals("USER") && action.getTargetId().equals("55")
                && action.getAction().equals("WARN") && action.getReason().equals("Lenguaje ofensivo en una oferta")
                && action.getCreatedAt().equals(NOW) && action.getSuspensionUntil() == null));
        verify(notices).save(argThat((ModerationNotice notice) -> notice.getRecipient() == account
                && notice.getTargetType().equals("USER") && notice.getTargetId().equals("55")
                && notice.getAction().equals("WARN") && notice.getReason().equals("Lenguaje ofensivo en una oferta")));
        assertThat(response.id()).isEqualTo(901L);
        assertThat(response.actorId()).isEqualTo("7");
        assertThat(response.targetId()).isEqualTo(55L);
        assertThat(response.action()).isEqualTo("WARN");
        assertThat(response.reason()).isEqualTo("Lenguaje ofensivo en una oferta");
        assertThat(response.createdAt()).isEqualTo(NOW);
    }

    @Test void warningDoesNotChangeTheAccountNorRevokeItsSessions() {
        UserAccount account = account(55L, AccountStatus.ACTIVE, AccountRole.USER);
        when(accounts.findById(55L)).thenReturn(Optional.of(account));
        savedActionsGetIds();

        service.warnAccount("7", 55L, "Primera advertencia");

        verify(account, never()).suspend(any(), any(), any());
        verify(account, never()).setStatus(any(), any());
        verifyNoInteractions(sessions);
    }

    @Test void aSuspendedAccountCanBeWarned() {
        UserAccount account = account(55L, AccountStatus.SUSPENDED, AccountRole.USER);
        when(accounts.findById(55L)).thenReturn(Optional.of(account));
        savedActionsGetIds();

        assertThat(service.warnAccount("7", 55L, "Antes de restaurar").action()).isEqualTo("WARN");

        verify(notices).save(any(ModerationNotice.class));
    }

    @Test void aModeratorCannotWarnAnAdministratorAndNothingIsSaved() {
        UserAccount target = account(55L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        UserAccount moderator = account(7L, AccountStatus.ACTIVE, AccountRole.MODERATOR);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        when(accounts.findWithRolesById(7L)).thenReturn(Optional.of(moderator));

        assertThatThrownBy(() -> service.warnAccount("7", 55L, "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ADMIN_WARNING_FORBIDDEN));

        verifyNoInteractions(actions, notices, sessions);
    }

    @Test void anActorThatCannotBeResolvedCannotWarnAnAdministrator() {
        UserAccount target = account(55L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        when(accounts.findWithRolesById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.warnAccount("99", 55L, "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ADMIN_WARNING_FORBIDDEN));
        assertThatThrownBy(() -> service.warnAccount("SYSTEM", 55L, "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ADMIN_WARNING_FORBIDDEN));

        verifyNoInteractions(actions, notices);
    }

    @Test void anAdministratorCanWarnAnotherEvenWhenItIsTheOnlyActiveOne() {
        UserAccount target = account(55L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        UserAccount actor = account(7L, AccountStatus.ACTIVE, AccountRole.ADMIN);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        when(accounts.findWithRolesById(7L)).thenReturn(Optional.of(actor));
        savedActionsGetIds();

        service.warnAccount("7", 55L, "Uso indebido de la cuenta");

        verify(actions).save(any(ModerationAction.class));
        // La regla de la última administradora y sus bloqueos son de la suspensión, no de una advertencia.
        verify(accounts, never()).findAllByRoleAndStatusForUpdate(any(), any());
    }

    @Test void aModeratorCanWarnAModeratorOrACompanyAccount() {
        for (AccountRole role : new AccountRole[] { AccountRole.MODERATOR, AccountRole.EMPLOYER }) {
            UserAccount target = account(55L, AccountStatus.ACTIVE, role);
            when(accounts.findById(55L)).thenReturn(Optional.of(target));
            savedActionsGetIds();

            assertThat(service.warnAccount("7", 55L, "Advertencia").action()).isEqualTo("WARN");
        }
        verify(accounts, never()).findWithRolesById(anyLong());
    }

    @Test void warningANonAdministratorNeverLooksUpTheActor() {
        UserAccount target = account(55L, AccountStatus.ACTIVE, AccountRole.USER);
        when(accounts.findById(55L)).thenReturn(Optional.of(target));
        savedActionsGetIds();

        service.warnAccount("7", 55L, "Advertencia");

        verify(accounts, never()).findWithRolesById(anyLong());
    }

    @Test void warningAnUnknownAccountIsAccountNotFoundAndNothingIsSaved() {
        when(accounts.findById(55L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.warnAccount("7", 55L, "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ACCOUNT_NOT_FOUND));

        verifyNoInteractions(actions, notices);
    }

    @Test void aBlankReasonRegistersNothing() {
        assertThatThrownBy(() -> service.warnAccount("7", 55L, "   "))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REASON_REQUIRED));
        assertThatThrownBy(() -> service.warnAccount("7", 55L, null))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REASON_REQUIRED));

        verifyNoInteractions(actions, notices);
    }

    @Test void theHistoryReturnsTheSameObjectAWarningReturns() {
        UserAccount account = account(55L, AccountStatus.ACTIVE, AccountRole.USER);
        when(accounts.findById(55L)).thenReturn(Optional.of(account));
        savedActionsGetIds();
        var warned = service.warnAccount("7", 55L, "Motivo");
        ModerationAction stored = new ModerationAction("7", "USER", "55", "WARN", "Motivo", NOW);
        org.springframework.test.util.ReflectionTestUtils.setField(stored, "id", 901L);
        var pageable = org.springframework.data.domain.PageRequest.of(0, 20);
        when(actions.findAll(pageable)).thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(stored), pageable, 1));

        assertThat(service.actionHistory(pageable).getContent()).singleElement().isEqualTo(warned);
    }


    private static UserAccount account(long id, AccountStatus status, AccountRole role) {
        UserAccount account = mock(UserAccount.class);
        lenient().when(account.getId()).thenReturn(id);
        lenient().when(account.getStatus()).thenReturn(status);
        lenient().when(account.getRoles()).thenReturn(EnumSet.of(AccountRole.USER, role));
        return account;
    }

    private JobOffer offerInModeration(long id) {
        UserAccount author = mock(UserAccount.class);
        OfferCategory category = new OfferCategory("Construcción", NOW);
        JobOffer offer = new JobOffer(author, category, OfferType.JOB, "Albañil", "Descripción",
                "Responsabilidades", "Puerto Asís", new BigDecimal("100"), null, null, NOW);
        org.springframework.test.util.ReflectionTestUtils.setField(offer, "id", id);
        org.springframework.test.util.ReflectionTestUtils.setField(category, "id", 3L);
        lenient().when(author.getId()).thenReturn(5L);
        when(offers.findById(id)).thenReturn(Optional.of(offer));
        return offer;
    }

    @Test void closingAnOfferByModerationClosesItsOpenApplications() {
        JobOffer offer = offerInModeration(12L);
        offer.activate(NOW);

        var response = service.moderateOffer("7", 12L, "CLOSE", "Vacante cubierta fuera de la plataforma");

        assertThat(response.status()).isEqualTo(OfferStatus.CLOSED);
        verify(applicationClosure).closeOpenApplications(12L);
    }

    @Test void otherModerationActionsLeaveTheApplicationsAlone() {
        for (String action : new String[] {"HIDE", "REJECT"}) {
            JobOffer offer = offerInModeration(12L);
            if ("HIDE".equals(action)) offer.activate(NOW);

            service.moderateOffer("7", 12L, action, "Motivo");
        }

        verify(applicationClosure, never()).closeOpenApplications(anyLong());
    }

    @Test void aCloseThatTheOfferCannotTakeLeavesTheApplicationsAlone() {
        JobOffer offer = offerInModeration(12L);
        offer.activate(NOW);
        offer.close(NOW);

        assertThatThrownBy(() -> service.moderateOffer("7", 12L, "CLOSE", "Motivo"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_STATE_INVALID));

        verify(applicationClosure, never()).closeOpenApplications(anyLong());
    }

    @Test void offerDecisionChangesVisibilityAndRecordsActorAndReason() {
        UserAccount author = mock(UserAccount.class);
        UserAccount moderator = mock(UserAccount.class);
        OfferCategory category = new OfferCategory("Construcción", NOW);
        JobOffer offer = new JobOffer(author, category, OfferType.JOB, "Albañil", "Descripción",
                "Responsabilidades", "Puerto Asís", new BigDecimal("100"), null, null, NOW);
        org.springframework.test.util.ReflectionTestUtils.setField(offer, "id", 12L);
        org.springframework.test.util.ReflectionTestUtils.setField(category, "id", 3L);
        when(author.getId()).thenReturn(5L);
        when(offers.findById(12L)).thenReturn(Optional.of(offer));

        var response = service.moderateOffer("7", 12L, "REJECT", "Información insuficiente");

        assertThat(response.id()).isEqualTo(12L);
        assertThat(response.status()).isEqualTo(OfferStatus.REJECTED);
        assertThat(response.reviewReason()).isEqualTo("Información insuficiente");
        assertThat(offer.getStatus()).isEqualTo(OfferStatus.REJECTED);
        assertThat(offer.getReviewReason()).isEqualTo("Información insuficiente");
        verify(actions).save(argThat((ModerationAction action) -> action.getActorId().equals("7")
                && action.getTargetType().equals("OFFER") && action.getTargetId().equals("12")
                && action.getReason().equals("Información insuficiente")));
        verify(notices).save(argThat((ModerationNotice notice) -> notice.getRecipient() == author
                && notice.getReason().equals("Información insuficiente")));
        verifyNoInteractions(sessions);
    }

    // ---- avisos propios: leer, marcar y contar ------------------------------------------------------------

    private UserAccount recipient(long id) {
        UserAccount account = mock(UserAccount.class);
        when(account.getId()).thenReturn(id);
        when(accounts.findById(id)).thenReturn(Optional.of(account));
        return account;
    }

    private ModerationNotice noticeOf(UserAccount recipient, long id, Instant readAt) {
        ModerationNotice notice = new ModerationNotice(recipient, "OFFER", "12", "HIDE", "Motivo", NOW.minusSeconds(60));
        org.springframework.test.util.ReflectionTestUtils.setField(notice, "id", id);
        org.springframework.test.util.ReflectionTestUtils.setField(notice, "readAt", readAt);
        return notice;
    }

    @Test void markingAnOwnNoticeReadSetsTheDateAndReturnsTheNotice() {
        UserAccount account = recipient(5L);
        ModerationNotice notice = noticeOf(account, 40L, null);
        when(notices.findByIdAndRecipient_Id(40L, 5L)).thenReturn(Optional.of(notice));

        var response = service.markNoticeRead("5", 40L);

        assertThat(response.id()).isEqualTo(40L);
        assertThat(response.readAt()).isEqualTo(NOW);
        assertThat(notice.getReadAt()).isEqualTo(NOW);
    }

    @Test void theReadDateHasTheDatabasePrecisionSoRepeatingTheCallAnswersTheSameInstant() {
        Instant withNanos = NOW.plusNanos(123_456_789);
        ModerationService precise = new ModerationService(accounts, offers, reports, appeals, actions, notices, sessions,
                applicationClosure, targets, reportsCascade, accountView, Clock.fixed(withNanos, ZoneOffset.UTC));
        UserAccount account = recipient(5L);
        ModerationNotice notice = noticeOf(account, 40L, null);
        when(notices.findByIdAndRecipient_Id(40L, 5L)).thenReturn(Optional.of(notice));

        var response = precise.markNoticeRead("5", 40L);

        assertThat(response.readAt()).isEqualTo(NOW.plusNanos(123_456_000));
        precise.markAllNoticesRead("5");
        verify(notices).markAllRead(5L, NOW.plusNanos(123_456_000));
    }

    @Test void markingAReadNoticeAgainKeepsItsOriginalDate() {
        UserAccount account = recipient(5L);
        Instant firstRead = NOW.minusSeconds(3600);
        ModerationNotice notice = noticeOf(account, 40L, firstRead);
        when(notices.findByIdAndRecipient_Id(40L, 5L)).thenReturn(Optional.of(notice));

        var response = service.markNoticeRead("5", 40L);

        assertThat(response.readAt()).isEqualTo(firstRead);
    }

    @Test void aNoticeOfAnotherPersonAndOneThatDoesNotExistGiveTheSameError() {
        recipient(5L);
        when(notices.findByIdAndRecipient_Id(41L, 5L)).thenReturn(Optional.empty());
        when(notices.findByIdAndRecipient_Id(999L, 5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.markNoticeRead("5", 41L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.NOTICE_NOT_FOUND));
        assertThatThrownBy(() -> service.markNoticeRead("5", 999L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.NOTICE_NOT_FOUND));
    }

    @Test void markingAllReadOnlyAsksForTheRecipientsOwnNoticesWithTheClockInstant() {
        recipient(5L);

        service.markAllNoticesRead("5");

        verify(notices).markAllRead(5L, NOW);
        verifyNoMoreInteractions(notices);
    }

    @Test void theUnreadCountIsTheRecipientsOwn() {
        recipient(5L);
        when(notices.countByRecipient_IdAndReadAtIsNull(5L)).thenReturn(3L);

        assertThat(service.unreadNoticeCount("5").count()).isEqualTo(3L);
    }

    @Test void noticeOperationsOfAnUnknownAccountFailWithAccountNotFound() {
        assertThatThrownBy(() -> service.unreadNoticeCount("SYSTEM"))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ACCOUNT_NOT_FOUND));
        assertThatThrownBy(() -> service.markNoticeRead("77", 1L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ACCOUNT_NOT_FOUND));
    }
}
