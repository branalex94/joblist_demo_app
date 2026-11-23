package co.brandon.bolsatrabajo.moderation.application;

import java.time.Instant;

import org.springframework.stereotype.Component;

import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportStatus;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationNoticeRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationReportRepository;

/**
 * Cuando un moderador decide sobre una oferta, resuelve en la misma transacción todos sus reportes abiertos con el
 * mismo motivo: rechazar u ocultar los resuelve como válidos ({@code RESOLVED}); aprobar, restaurar o cerrar los
 * descarta ({@code DISMISSED}), y al cerrar el motivo indica que la oferta se cerró. Cada reporte queda auditado y
 * quien lo hizo recibe su aviso, igual que al resolverlo uno por uno.
 */
@Component
public class OfferReportsCascade {
    private static final int MAX_REASON = 1000;

    private final ModerationReportRepository reports;
    private final ModerationActionRepository actions;
    private final ModerationNoticeRepository notices;

    public OfferReportsCascade(ModerationReportRepository reports, ModerationActionRepository actions,
            ModerationNoticeRepository notices) {
        this.reports = reports;
        this.actions = actions;
        this.notices = notices;
    }

    public void apply(String actor, long offerId, String action, String reason, Instant now) {
        ReportStatus outcome = switch (action) {
            case "REJECT", "HIDE" -> ReportStatus.RESOLVED;
            case "APPROVE", "RESTORE", "CLOSE" -> ReportStatus.DISMISSED;
            default -> null;
        };
        if (outcome == null) {
            return;
        }
        String decision = outcome == ReportStatus.RESOLVED ? "RESOLVE" : "DISMISS";
        String text = "CLOSE".equals(action) ? "La oferta se cerró. " + reason : reason;
        if (text.length() > MAX_REASON) {
            text = text.substring(0, MAX_REASON);
        }
        for (ModerationReport report : reports.findAllByTargetTypeAndTargetIdAndStatusOrderByIdAsc(
                ReportTargetType.OFFER, offerId, ReportStatus.OPEN)) {
            report.resolve(outcome, actor, text, now);
            String reportId = String.valueOf(report.getId());
            actions.save(new ModerationAction(actor, "REPORT", reportId, decision, text, now));
            notices.save(new ModerationNotice(report.getReporter(), "REPORT", reportId, decision, text, now));
        }
    }
}
