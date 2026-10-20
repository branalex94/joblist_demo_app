package co.brandon.bolsatrabajo.offers.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OfferReviewRequest(boolean approved, @Size(max = 1000) String reason) {
}
