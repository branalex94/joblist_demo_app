package co.brandon.bolsatrabajo.applications.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;

public record EmployerApplicationResponse(long id, long offerId, String offerTitle, String applicantName,
        ApplicationStatus status, Instant appliedAt, boolean contactAvailable) {}
