package co.brandon.bolsatrabajo.moderation.application;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import co.brandon.bolsatrabajo.moderation.dto.ReportTargetSummary;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

/** Arma el resumen del objetivo de varios reportes con una consulta de ofertas y una de cuentas, no una por reporte. */
@Component
public class ReportTargetSummaries {
    private final JobOfferRepository offers;
    private final UserAccountRepository accounts;

    public ReportTargetSummaries(JobOfferRepository offers, UserAccountRepository accounts) {
        this.offers = offers;
        this.accounts = accounts;
    }

    /** Resumen por id de reporte; un reporte cuyo objetivo ya no existe no aparece en el resultado. */
    public Map<Long, ReportTargetSummary> forReports(Collection<ModerationReport> reports) {
        Set<Long> offerIds = idsOf(reports, ReportTargetType.OFFER);
        Set<Long> accountIds = idsOf(reports, ReportTargetType.USER);
        Map<Long, JobOffer> offerById = offerIds.isEmpty() ? Map.of()
                : offers.findAllByIdIn(offerIds).stream().collect(Collectors.toMap(JobOffer::getId, offer -> offer));
        Map<Long, UserAccount> accountById = accountIds.isEmpty() ? Map.of()
                : accounts.findAllById(accountIds).stream()
                        .collect(Collectors.toMap(UserAccount::getId, account -> account));

        Map<Long, ReportTargetSummary> summaries = new HashMap<>();
        for (ModerationReport report : reports) {
            ReportTargetSummary summary = report.getTargetType() == ReportTargetType.OFFER
                    ? offerSummary(offerById.get(report.getTargetId()))
                    : accountSummary(accountById.get(report.getTargetId()));
            if (summary != null) summaries.put(report.getId(), summary);
        }
        return summaries;
    }

    public ReportTargetSummary forReport(ModerationReport report) {
        return forReports(List.of(report)).get(report.getId());
    }

    private static Set<Long> idsOf(Collection<ModerationReport> reports, ReportTargetType type) {
        return reports.stream().filter(report -> report.getTargetType() == type).map(ModerationReport::getTargetId)
                .collect(Collectors.toSet());
    }

    private static ReportTargetSummary offerSummary(JobOffer offer) {
        if (offer == null) return null;
        UserAccount author = offer.getAuthor();
        return new ReportTargetSummary(offer.getTitle(), offer.getStatus(), author.getId(), author.getFullName(),
                author.getStatus());
    }

    private static ReportTargetSummary accountSummary(UserAccount account) {
        if (account == null) return null;
        return new ReportTargetSummary(null, null, account.getId(), account.getFullName(), account.getStatus());
    }
}
