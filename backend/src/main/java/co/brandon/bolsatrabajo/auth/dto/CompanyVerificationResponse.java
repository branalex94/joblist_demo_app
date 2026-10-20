package co.brandon.bolsatrabajo.auth.dto;

import java.time.Instant;

import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;

public record CompanyVerificationResponse(
        long id, long accountId, String companyName, String taxId, CompanyVerificationStatus status,
        String reviewReason, Instant submittedAt, Instant reviewedAt, String reviewedBy) {}
