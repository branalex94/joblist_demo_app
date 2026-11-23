package co.brandon.bolsatrabajo.moderation.domain;

import java.util.EnumSet;
import java.util.Set;

/** Categoría de un reporte. Cada valor declara los tipos de objetivo a los que aplica. */
public enum ReportCategory {
    // Solo ofertas
    SUSPICIOUS_OFFER(ReportTargetType.OFFER),
    FALSE_INFORMATION(ReportTargetType.OFFER),
    INAPPROPRIATE_CONTENT(ReportTargetType.OFFER),
    SCAM(ReportTargetType.OFFER),
    SPAM(ReportTargetType.OFFER),
    ILLEGAL(ReportTargetType.OFFER),
    // Solo usuarios
    IMPERSONATION(ReportTargetType.USER),
    HARASSMENT(ReportTargetType.USER),
    SUSPICIOUS_BEHAVIOR(ReportTargetType.USER),
    SCAM_ATTEMPT(ReportTargetType.USER),
    // Ambos objetivos
    PRIVACY(ReportTargetType.OFFER, ReportTargetType.USER),
    OTHER(ReportTargetType.OFFER, ReportTargetType.USER);

    private final Set<ReportTargetType> targets;

    ReportCategory(ReportTargetType first, ReportTargetType... rest) {
        this.targets = EnumSet.of(first, rest);
    }

    public boolean appliesTo(ReportTargetType targetType) {
        return targets.contains(targetType);
    }
}
