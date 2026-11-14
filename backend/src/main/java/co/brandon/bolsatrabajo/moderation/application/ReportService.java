package co.brandon.bolsatrabajo.moderation.application;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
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
    private static final long REVIEW_THRESHOLD = 10;
    private final ModerationReportRepository reports;
    private final UserAccountRepository accounts;
    private final JobOfferRepository offers;
    private final Clock clock;
    private final ModerationActionRepository actions;
    private final ModerationNoticeRepository notices;
    private final RefreshTokenRepository sessions;

    public ReportService(ModerationReportRepository reports, UserAccountRepository accounts,
            JobOfferRepository offers, Clock clock, ModerationActionRepository actions,
            ModerationNoticeRepository notices, RefreshTokenRepository sessions) {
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
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "An active verified account is required");
        }
        validateTarget(reporter, request);
        String key = deduplicationKey(reporter.getId(), request.targetType(), request.targetId());
        if (reports.existsByCurrentDeduplicationKey(key)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have an active report for this target");
        }
        var now = clock.instant();
        try {
            ModerationReport report = reports.save(new ModerationReport(reporter, request.targetType(),
                    request.targetId(), request.category(), normalize(request.explanation()), now));
            long openReports = reports.countByTargetTypeAndTargetIdAndStatus(request.targetType(),
                    request.targetId(), ReportStatus.OPEN);
            if (request.targetType() == ReportTargetType.OFFER && openReports >= REVIEW_THRESHOLD) {
                offers.findById(request.targetId()).ifPresent(offer -> offer.flagForReview(now));
            } else if (request.targetType() == ReportTargetType.USER) {
                applyRepeatOffenderRule(request.targetId(), now);
            }
            return response(report);
        } catch (DataIntegrityViolationException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You already have an active report for this target");
        }
    }

    @Transactional(readOnly = true)
    public List<ModerationQueueItem> reviewQueue() {
        Map<String, QueueCount> grouped = new LinkedHashMap<>();
        for (ModerationReport report : reports.findAllByStatusOrderByCreatedAtAsc(ReportStatus.OPEN)) {
            String key = report.getTargetType().name() + ":" + report.getTargetId();
            grouped.compute(key, (ignored, current) -> current == null
                    ? new QueueCount(report.getTargetType(), report.getTargetId(), 1)
                    : new QueueCount(current.type(), current.targetId(), current.count() + 1));
        }
        return grouped.values().stream().map(item -> new ModerationQueueItem(item.type(), item.targetId(),
                item.count(), item.type() == ReportTargetType.OFFER && item.count() >= REVIEW_THRESHOLD)).toList();
    }

    private void validateTarget(UserAccount reporter, CreateReportRequest request) {
        if (request.targetType() == ReportTargetType.USER) {
            UserAccount target = accounts.findById(request.targetId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reported user not found"));
            if (target.getId().equals(reporter.getId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot report your own account");
            }
        } else if (!offers.existsById(request.targetId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reported offer not found");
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
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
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
    private record QueueCount(ReportTargetType type, Long targetId, long count) {}
}
