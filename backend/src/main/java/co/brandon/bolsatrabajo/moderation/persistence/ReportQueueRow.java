package co.brandon.bolsatrabajo.moderation.persistence;

/** Una fila de la cola de revisión: un objetivo con la cantidad de reportes abiertos que tiene. */
public interface ReportQueueRow {
    String getTargetType();

    Long getTargetId();

    Long getReportCount();
}
