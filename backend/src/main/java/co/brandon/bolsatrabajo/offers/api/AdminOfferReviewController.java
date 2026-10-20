package co.brandon.bolsatrabajo.offers.api;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.offers.application.OfferService;
import co.brandon.bolsatrabajo.offers.dto.OfferResponse;
import co.brandon.bolsatrabajo.offers.dto.OfferReviewRequest;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/offers")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminOfferReviewController {
    private final OfferService offers;
    private final ModerationService moderation;

    public AdminOfferReviewController(OfferService offers, ModerationService moderation) { this.offers = offers; this.moderation = moderation; }

    @GetMapping("/pending")
    public List<OfferResponse> pending() { return offers.pendingReview(); }

    @PatchMapping("/{offerId}/review")
    public void review(org.springframework.security.core.Authentication authentication, @PathVariable long offerId, @Valid @RequestBody OfferReviewRequest request) {
        moderation.moderateOffer(authentication.getName(), offerId, request.approved() ? "APPROVE" : "REJECT", request.reason());
    }
}
