package co.brandon.bolsatrabajo.auth.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;

public record CompanyVerificationResponse(
        long id, long accountId, String requesterName, String companyName, String taxId, String checkDigit,
        CompanyVerificationStatus status, String reviewReason, Instant submittedAt, Instant reviewedAt, String reviewedBy) {}
