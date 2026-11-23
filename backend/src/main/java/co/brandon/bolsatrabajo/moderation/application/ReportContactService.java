package co.brandon.bolsatrabajo.moderation.application;

import java.time.Clock;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.contact.WhatsAppLinkBuilder;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import co.brandon.bolsatrabajo.moderation.dto.ReportContactResponse;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationReportRepository;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

/**
 * Entrega a quien modera el teléfono de la cuenta de un reporte (el autor de la oferta o la cuenta reportada) y
 * registra en el historial de moderación quién la abrió, sobre quién y desde qué reporte. No avisa a la cuenta
 * contactada y no entrega nada del reportante.
 */
@Service
public class ReportContactService {
    static final String ACTION = "CONTACT_OPENED";

    private final ModerationReportRepository reports;
    private final JobOfferRepository offers;
    private final UserAccountRepository accounts;
    private final ModerationActionRepository actions;
    private final WhatsAppLinkBuilder whatsApp;
    private final Clock clock;

    public ReportContactService(ModerationReportRepository reports, JobOfferRepository offers,
            UserAccountRepository accounts, ModerationActionRepository actions, WhatsAppLinkBuilder whatsApp,
            Clock clock) {
        this.reports = reports;
        this.offers = offers;
        this.accounts = accounts;
        this.actions = actions;
        this.whatsApp = whatsApp;
        this.clock = clock;
    }

    @Transactional
    public ReportContactResponse contact(String actor, long reportId) {
        ModerationReport report = reports.findById(reportId)
                .orElseThrow(() -> new ApiException(ErrorCode.REPORT_NOT_FOUND));
        UserAccount account;
        String reason;
        String message;
        if (report.getTargetType() == ReportTargetType.OFFER) {
            JobOffer offer = offers.findById(report.getTargetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.REPORTED_OFFER_NOT_FOUND));
            account = offer.getAuthor();
            reason = "Reporte #" + reportId + " sobre la oferta #" + offer.getId();
            message = "Hola, te escribe el equipo de moderación por la oferta \"" + offer.getTitle() + "\".";
        } else {
            account = accounts.findById(report.getTargetId())
                    .orElseThrow(() -> new ApiException(ErrorCode.REPORTED_USER_NOT_FOUND));
            reason = "Reporte #" + reportId;
            message = "Hola, te escribe el equipo de moderación por un reporte sobre tu cuenta.";
        }
        actions.save(new ModerationAction(actor, "USER", String.valueOf(account.getId()), ACTION, reason,
                clock.instant()));
        return new ReportContactResponse(account.getId(), account.getFullName(), account.getPhone(),
                whatsApp.linkWithText(account.getPhone(), message));
    }
}
