package co.brandon.bolsatrabajo.offers.dto;

import java.math.BigDecimal;
import java.time.Instant;

import co.brandon.bolsatrabajo.offers.domain.OfferType;

public record PublicOfferResponse(long id, long authorId, String authorName, long categoryId, String categoryName,
        OfferType type, String title, String description, String responsibilities, String municipality,
        BigDecimal salaryMin, BigDecimal salaryMax, String contactEmail, Instant createdAt) {}
