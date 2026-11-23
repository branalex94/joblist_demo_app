package co.brandon.bolsatrabajo.offers.dto;

import java.math.BigDecimal;
import java.time.Instant;

import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.domain.OfferType;

public record OfferResponse(
        long id, long authorId, String authorName, String authorPhone,
        long categoryId, String categoryName, OfferType type, String title, String description,
        String responsibilities, String municipality, BigDecimal salaryMin, BigDecimal salaryMax,
        String address, String contactEmail, OfferStatus status, String reviewReason, Instant createdAt,
        Instant updatedAt, boolean reportedForReview) {}
