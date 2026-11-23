package co.brandon.bolsatrabajo.moderation.application;

import java.time.Clock;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportCategory;
import co.brandon.bolsatrabajo.moderation.domain.ReportStatus;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import co.brandon.bolsatrabajo.moderation.dto.CreateReportRequest;
import co.brandon.bolsatrabajo.moderation.dto.ModerationQueueItem;
import co.brandon.bolsatrabajo.moderation.dto.ReportResponse;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationReportRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationNoticeRepository;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@Service
public class ReportService {
    private final long reviewThreshold;
    private final ModerationReportRepository reports;
    private final UserAccountRepository accounts;
    private final JobOfferRepository offers;
    private final Clock clock;
    private final ModerationActionRepository actions;
    private final ModerationNoticeRepository notices;
    private final RefreshTokenRepository sessions;

    public ReportService(ModerationReportRepository reports, UserAccountRepository accounts,
            JobOfferRepository offers, Clock clock, ModerationActionRepository actions,
            ModerationNoticeRepository notices, RefreshTokenRepository sessions,
            @Value("${app.moderation.offer-report-threshold:3}") long reviewThreshold) {
        if (reviewThreshold < 1) {
            throw new IllegalArgumentException(
                    "app.moderation.offer-report-threshold (APP_MODERATION_OFFER_REPORT_THRESHOLD) debe ser al menos 1");
        }
        this.reviewThreshold = reviewThreshold;
        this.reports = reports;
        this.accounts = accounts;
        this.offers = offers;
        this.clock = clock;
        this.actions = actions;
        this.notices = notices;
        this.sessions = sessions;
    }

    @Transactional
    public ReportResponse submit(String subject, CreateReportRequest request) {
        UserAccount reporter = findAccount(subject);
        if (reporter.getStatus() != AccountStatus.ACTIVE || !reporter.isPhoneVerified()) {
            throw new ApiException(ErrorCode.VERIFIED_ACCOUNT_REQUIRED);
        }
        validateCategory(request);
        validateTarget(reporter, request);
        String key = deduplicationKey(reporter.getId(), request.targetType(), request.targetId());
        if (reports.existsByCurrentDeduplicationKey(key)) {
            throw new ApiException(ErrorCode.REPORT_ALREADY_OPEN);
        }
        var now = clock.instant();
        try {
            ModerationReport report = reports.save(new ModerationReport(reporter, request.targetType(),
                    request.targetId(), request.category(), normalize(request.explanation()), now));
            long openReports = reports.countByTargetTypeAndTargetIdAndStatus(request.targetType(),
                    request.targetId(), ReportStatus.OPEN);
            if (request.targetType() == ReportTargetType.OFFER && openReports >= reviewThreshold) {
                sendOfferToReview(request.targetId(), openReports, now);
            } else if (request.targetType() == ReportTargetType.USER) {
                applyRepeatOffenderRule(request.targetId(), now);
            }
            return response(report);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(ErrorCode.REPORT_ALREADY_OPEN);
        }
    }

    @Transactional(readOnly = true)
    public Page<ModerationQueueItem> reviewQueue(Pageable pageable) {
        return reports.openQueue(pageable).map(row -> {
            ReportTargetType type = ReportTargetType.valueOf(row.getTargetType());
            long count = row.getReportCount();
            return new ModerationQueueItem(type, row.getTargetId(), count,
                    type == ReportTargetType.OFFER && count >= reviewThreshold);
        });
    }

    /**
     * Envía una oferta activa a revisión al cruzar el umbral. Se relee con bloqueo de escritura y se vuelve a
     * comprobar el estado: dos reportes simultáneos producen un solo envío, un solo registro y un solo aviso.
     */
    private void sendOfferToReview(Long offerId, long openReports, java.time.Instant now) {
        offers.findByIdForUpdate(offerId).ifPresent(offer -> {
            String reason = "La oferta recibió " + openReports + " reportes de personas distintas y está en revisión.";
            if (!offer.sendToReview(reason, now)) return;
            actions.save(new ModerationAction("SYSTEM", "OFFER", String.valueOf(offerId), "SENT_TO_REVIEW", reason, now));
            notices.save(new ModerationNotice(offer.getAuthor(), "OFFER", String.valueOf(offerId), "SENT_TO_REVIEW",
                    reason, now));
        });
    }

    private void validateCategory(CreateReportRequest request) {
        if (!request.category().appliesTo(request.targetType())) {
            throw fieldError(ErrorCode.REPORT_CATEGORY_NOT_ALLOWED, "category");
        }
        if (request.category() == ReportCategory.OTHER && normalize(request.explanation()) == null) {
            throw fieldError(ErrorCode.REPORT_EXPLANATION_REQUIRED, "explanation");
        }
    }

    private static ApiException fieldError(ErrorCode code, String field) {
        return new ApiException(code, code.defaultMessage(),
                List.of(new ApiErrorDetail(field, code.name(), code.defaultMessage())));
    }

    private void validateTarget(UserAccount reporter, CreateReportRequest request) {
        if (request.targetType() == ReportTargetType.USER) {
            UserAccount target = accounts.findById(request.targetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.REPORTED_USER_NOT_FOUND));
            if (target.getId().equals(reporter.getId())) {
                throw new ApiException(ErrorCode.CANNOT_REPORT_OWN_ACCOUNT);
            }
        } else if (!offers.existsById(request.targetId())) {
            throw new ApiException(ErrorCode.REPORTED_OFFER_NOT_FOUND);
        }
    }

    private void applyRepeatOffenderRule(Long targetId, java.time.Instant now) {
        var priorTemporarySuspension = actions.findFirstByTargetTypeAndTargetIdAndActionAndSuspensionUntilIsNotNullOrderByCreatedAtDesc(
                "USER", String.valueOf(targetId), "SUSPENDED");
        if (priorTemporarySuspension.isEmpty()) return;
        UserAccount target = accounts.findById(targetId).orElse(null);
        if (target == null || target.getStatus() != AccountStatus.ACTIVE) return;
        // Las cuentas administradoras no se suspenden automáticamente: los reportes quedan para revisión manual.
        if (target.getRoles().contains(AccountRole.ADMIN)) return;
        long newReporters = reports.countDistinctValidReportersSince(ReportTargetType.USER, targetId,
                priorTemporarySuspension.get().getCreatedAt());
        if (newReporters < 5) return;
        String reason = "Suspensión permanente automática tras cinco reportes válidos posteriores a una suspensión temporal";
        target.suspend(now, null, reason);
        sessions.revokeAllBySubject(String.valueOf(targetId));
        actions.save(new ModerationAction("SYSTEM", "USER", String.valueOf(targetId), "SUSPENDED_PERMANENT",
                reason, now));
        notices.save(new ModerationNotice(target, "USER", String.valueOf(targetId), "SUSPENDED_PERMANENT",
                reason, now));
    }

    private UserAccount findAccount(String subject) {
        try {
            return accounts.findById(Long.parseLong(subject))
                    .orElseThrow(() -> new ApiException(ErrorCode.ACCOUNT_NOT_FOUND));
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
    }

    private static String deduplicationKey(Long reporterId, ReportTargetType type, Long targetId) {
        return type.name() + ":" + targetId + ":" + reporterId;
    }
    private static String normalize(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static ReportResponse response(ModerationReport report) {
        return new ReportResponse(report.getId(), report.getTargetType(), report.getTargetId(),
                report.getCategory(), report.getStatus(), report.getCreatedAt());
    }
}
