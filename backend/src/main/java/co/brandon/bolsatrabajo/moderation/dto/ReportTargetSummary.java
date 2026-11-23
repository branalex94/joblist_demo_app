package co.brandon.bolsatrabajo.moderation.dto;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;

/**
 * Resumen del objetivo de un reporte para quien lo modera. {@code title} y {@code offerStatus} solo existen en los
 * reportes de ofertas; {@code accountId} es la cuenta contactable (el autor de la oferta o la cuenta reportada).
 * No lleva teléfono ni datos de quien reportó.
 */
public record ReportTargetSummary(String title, OfferStatus offerStatus, long accountId, String accountName,
        AccountStatus accountStatus) {}
