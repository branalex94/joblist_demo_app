package co.brandon.bolsatrabajo.offers.api;

import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.offers.application.OfferService;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.dto.OfferResponse;
import co.brandon.bolsatrabajo.offers.dto.OfferReviewRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/offers")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminOfferReviewController {
    /** Propiedades por las que se puede ordenar el listado administrativo (se les suma {@code id} de desempate). */
    static final Set<String> SORTABLE = Set.of("createdAt", "updatedAt", "id");

    private final OfferService offers;
    private final ModerationService moderation;

    public AdminOfferReviewController(OfferService offers, ModerationService moderation) {
        this.offers = offers;
        this.moderation = moderation;
    }

    /**
     * Ofertas de un estado para moderar; sin {@code status} es la cola de pendientes. Orden por defecto: de la más
     * antigua a la más reciente (la primera en llegar se revisa primero), con {@code id} de desempate.
     */
    @GetMapping
    public ApiResponse<PageResponse<OfferResponse>> list(
            @RequestParam(defaultValue = "PENDING_REVIEW") OfferStatus status, Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(offers.adminOffers(status,
                PageRequests.resolve(pageable, Sort.by("createdAt"), SORTABLE))));
    }

    @PatchMapping("/{offerId}/review")
    public ApiResponse<OfferResponse> review(Authentication authentication, @PathVariable long offerId,
            @Valid @RequestBody OfferReviewRequest request) {
        return ApiResponse.ok(moderation.moderateOffer(authentication.getName(), offerId,
                request.approved() ? "APPROVE" : "REJECT", request.reason()));
    }
}
