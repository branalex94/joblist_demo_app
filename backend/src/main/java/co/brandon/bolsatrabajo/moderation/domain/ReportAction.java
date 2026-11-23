package co.brandon.bolsatrabajo.moderation.domain;

/** Acción que se aplica sobre el objetivo de un reporte al resolverlo; cada una vale para un solo tipo de objetivo. */
public enum ReportAction {
    HIDE(ReportTargetType.OFFER),
    CLOSE(ReportTargetType.OFFER),
    REJECT(ReportTargetType.OFFER),
    SUSPEND(ReportTargetType.USER);

    private final ReportTargetType target;

    ReportAction(ReportTargetType target) {
        this.target = target;
    }

    public boolean appliesTo(ReportTargetType targetType) {
        return target == targetType;
    }
}
