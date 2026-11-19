package co.brandon.bolsatrabajo.offers.dto;

import java.math.BigDecimal;

import co.brandon.bolsatrabajo.offers.domain.OfferType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record OfferRequest(
        @NotNull OfferType type,
        @NotNull @Positive Long categoryId,
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 5000) String description,
        @NotBlank @Size(max = 10000) String responsibilities,
        @NotBlank @Size(max = 80) String municipality,
        @DecimalMin("0.00") BigDecimal salaryMin,
        @DecimalMin("0.00") BigDecimal salaryMax,
        @Size(max = 240) String address,
        @Email @Size(max = 254) String contactEmail) {}
