package co.brandon.bolsatrabajo.offers.api;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.offers.application.OfferService;
import co.brandon.bolsatrabajo.offers.dto.OfferRequest;
import co.brandon.bolsatrabajo.offers.dto.OfferResponse;
import co.brandon.bolsatrabajo.offers.dto.PublicOfferResponse;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.common.web.SortWhitelist;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/offers")
public class OfferController {
    /** Propiedades por las que se puede ordenar la búsqueda pública (se suman al orden por fecha de creación). */
    static final java.util.Set<String> SORTABLE = java.util.Set.of("createdAt", "title", "municipality");

    private final OfferService offers;

    public OfferController(OfferService offers) {
        this.offers = offers;
    }

    @GetMapping
    public Page<PublicOfferResponse> search(@RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId, @RequestParam(required = false) OfferType type,
            @RequestParam(required = false) String municipality, Pageable pageable) {
        return offers.searchPublic(q, categoryId, type, municipality, SortWhitelist.require(pageable, SORTABLE));
    }

    @GetMapping("/{offerId}")
    public PublicOfferResponse publicOffer(@PathVariable long offerId) {
        return offers.publicOffer(offerId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OfferResponse create(Authentication authentication, @Valid @RequestBody OfferRequest request) {
        return offers.create(authentication.getName(), request);
    }

    @PatchMapping("/{offerId}")
    public OfferResponse update(Authentication authentication, @PathVariable long offerId,
            @Valid @RequestBody OfferRequest request) {
        return offers.update(authentication.getName(), offerId, request);
    }

    @PostMapping("/{offerId}/close")
    public OfferResponse close(Authentication authentication, @PathVariable long offerId) {
        return offers.close(authentication.getName(), offerId);
    }

    @GetMapping("/mine")
    public List<OfferResponse> ownOffers(Authentication authentication) {
        return offers.ownOffers(authentication.getName());
    }
}
