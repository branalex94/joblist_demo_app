package co.brandon.bolsatrabajo.offers.api;

import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.offers.application.OfferContactService;
import co.brandon.bolsatrabajo.offers.application.OfferService;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.offers.dto.OfferContactResponse;
import co.brandon.bolsatrabajo.offers.dto.OfferRequest;
import co.brandon.bolsatrabajo.offers.dto.OfferResponse;
import co.brandon.bolsatrabajo.offers.dto.PublicOfferResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/offers")
public class OfferController {
    /** Propiedades por las que se puede ordenar la búsqueda pública (se suman al orden por fecha de creación). */
    static final Set<String> SORTABLE = Set.of("createdAt", "title", "municipality");

    private final OfferService offers;
    private final OfferContactService contacts;

    public OfferController(OfferService offers, OfferContactService contacts) {
        this.offers = offers;
        this.contacts = contacts;
    }

    @GetMapping
    public ApiResponse<PageResponse<PublicOfferResponse>> search(@RequestParam(required = false) String q,
            @RequestParam(required = false) Long categoryId, @RequestParam(required = false) OfferType type,
            @RequestParam(required = false) String municipality, Pageable pageable) {
        // La consulta ya ordena por fecha de creación descendente; aquí solo se garantiza el desempate por id.
        return ApiResponse.ok(PageResponse.of(offers.searchPublic(q, categoryId, type, municipality,
                PageRequests.resolve(pageable, Sort.by("id"), SORTABLE))));
    }

    @GetMapping("/{offerId}")
    public ApiResponse<PublicOfferResponse> publicOffer(@PathVariable long offerId) {
        return ApiResponse.ok(offers.publicOffer(offerId));
    }

    /** El contacto del autor de un servicio; exige sesión (la ruta cae en {@code /api/**} autenticado). */
    @GetMapping("/{offerId}/contact")
    public ApiResponse<OfferContactResponse> contact(Authentication authentication, @PathVariable long offerId) {
        return ApiResponse.ok(contacts.contact(authentication.getName(), offerId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<OfferResponse> create(Authentication authentication, @Valid @RequestBody OfferRequest request) {
        return ApiResponse.created(offers.create(authentication.getName(), request));
    }

    @PatchMapping("/{offerId}")
    public ApiResponse<OfferResponse> update(Authentication authentication, @PathVariable long offerId,
            @Valid @RequestBody OfferRequest request) {
        return ApiResponse.ok(offers.update(authentication.getName(), offerId, request));
    }

    @PostMapping("/{offerId}/close")
    public ApiResponse<OfferResponse> close(Authentication authentication, @PathVariable long offerId) {
        return ApiResponse.ok(offers.close(authentication.getName(), offerId));
    }

    @GetMapping("/mine")
    public ApiResponse<PageResponse<OfferResponse>> ownOffers(Authentication authentication, Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(offers.ownOffers(authentication.getName(),
                PageRequests.resolve(pageable, Sort.by(Sort.Direction.DESC, "createdAt")))));
    }
}
