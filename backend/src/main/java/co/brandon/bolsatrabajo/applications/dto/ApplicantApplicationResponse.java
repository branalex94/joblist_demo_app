package co.brandon.bolsatrabajo.applications.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;

public record ApplicantApplicationResponse(long id, long offerId, String offerTitle,
        ApplicationStatus status, Instant appliedAt) {}
