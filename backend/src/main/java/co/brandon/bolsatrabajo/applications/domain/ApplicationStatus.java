package co.brandon.bolsatrabajo.applications.domain;

public enum ApplicationStatus {
    SUBMITTED,
    IN_REVIEW,
    ACCEPTED,
    REJECTED,
    WITHDRAWN,
    /** La oferta se cerró mientras la postulación seguía abierta; lo asigna el sistema, nunca la empresa. */
    CLOSED
}
