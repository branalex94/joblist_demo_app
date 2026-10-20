package co.brandon.bolsatrabajo.offers.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.dto.OfferRequest;
import co.brandon.bolsatrabajo.offers.dto.OfferResponse;
import co.brandon.bolsatrabajo.offers.dto.OfferReviewRequest;
import co.brandon.bolsatrabajo.offers.dto.PublicOfferResponse;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;
import co.brandon.bolsatrabajo.offers.persistence.OfferCategoryRepository;

@Service
public class OfferService {
    private final JobOfferRepository offers;
    private final OfferCategoryRepository categories;
    private final UserAccountRepository accounts;
    private final Clock clock;

    public OfferService(JobOfferRepository offers, OfferCategoryRepository categories,
            UserAccountRepository accounts, Clock clock) {
        this.offers = offers;
        this.categories = categories;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Transactional
    public OfferResponse create(String subject, OfferRequest request) {
        UserAccount author = findAccount(subject);
        if (!author.canPublishOffers()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "An active account with a verified phone and accepted terms is required");
        }
        OfferCategory category = findActiveCategory(request.categoryId());
        validateSalaryRange(request);
        Instant now = clock.instant();
        return response(offers.save(new JobOffer(author, category, request.type(), request.title().trim(),
                request.description().trim(), request.responsibilities().trim(), request.municipality().trim(),
                request.salaryMin(), request.salaryMax(), normalize(request.address()), now)));
    }

    @Transactional
    public OfferResponse update(String subject, long offerId, OfferRequest request) {
        UserAccount author = findAccount(subject);
        JobOffer offer = offers.findByIdAndAuthor_Id(offerId, author.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found"));
        if (offer.getStatus() != OfferStatus.PENDING_REVIEW && offer.getStatus() != OfferStatus.ACTIVE
                && offer.getStatus() != OfferStatus.INACTIVE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This offer can no longer be edited");
        }
        OfferCategory category = findActiveCategory(request.categoryId());
        validateSalaryRange(request);
        offer.update(category, request.type(), request.title().trim(), request.description().trim(),
                request.responsibilities().trim(), request.municipality().trim(), request.salaryMin(),
                request.salaryMax(), normalize(request.address()), clock.instant());
        return response(offer);
    }

    @Transactional
    public OfferResponse close(String subject, long offerId) {
        UserAccount author = findAccount(subject);
        JobOffer offer = offers.findByIdAndAuthor_Id(offerId, author.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found"));
        try {
            offer.close(clock.instant());
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage());
        }
        return response(offer);
    }

    @Transactional(readOnly = true)
    public List<OfferResponse> ownOffers(String subject) {
        UserAccount author = findAccount(subject);
        return offers.findAllByAuthor_IdOrderByCreatedAtDesc(author.getId()).stream()
                .map(OfferService::response).toList();
    }

    @Transactional(readOnly = true)
    public Page<PublicOfferResponse> searchPublic(String text, Long categoryId, OfferType type,
            String municipality, Pageable pageable) {
        return offers.searchPublic(normalize(text) == null ? "" : normalize(text), categoryId, type,
                normalize(municipality) == null ? "" : normalize(municipality), pageable)
                .map(OfferService::publicResponse);
    }

    @Transactional(readOnly = true)
    public PublicOfferResponse publicOffer(long offerId) {
        JobOffer offer = offers.findByIdAndStatus(offerId, OfferStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found"));
        return publicResponse(offer);
    }

    @Transactional(readOnly = true)
    public List<OfferResponse> pendingReview() {
        return offers.findAllByStatusOrderByCreatedAtAsc(OfferStatus.PENDING_REVIEW).stream()
                .map(OfferService::response).toList();
    }

    @Transactional
    public OfferResponse review(long offerId, OfferReviewRequest request) {
        JobOffer offer = offers.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Offer not found"));
        try {
            if (request.approved()) offer.approve(clock.instant());
            else {
                if (request.reason() == null || request.reason().isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A rejection reason is required");
                }
                offer.reject(request.reason().trim(), clock.instant());
            }
        } catch (IllegalStateException exception) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, exception.getMessage());
        }
        return response(offer);
    }

    private UserAccount findAccount(String subject) {
        try {
            return accounts.findById(Long.parseLong(subject))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        }
    }

    private OfferCategory findActiveCategory(Long categoryId) {
        return categories.findByIdAndActiveTrue(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Category is unavailable"));
    }

    private static void validateSalaryRange(OfferRequest request) {
        if (request.salaryMin() != null && request.salaryMax() != null
                && request.salaryMin().compareTo(request.salaryMax()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minimum salary cannot exceed maximum salary");
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static OfferResponse response(JobOffer offer) {
        return new OfferResponse(offer.getId(), offer.getAuthor().getId(), offer.getAuthor().getFullName(),
                offer.getAuthor().getPhone(), offer.getCategory().getId(), offer.getCategory().getName(),
                offer.getType(), offer.getTitle(), offer.getDescription(), offer.getResponsibilities(),
                offer.getMunicipality(), offer.getSalaryMin(), offer.getSalaryMax(), offer.getAddress(),
                offer.getStatus(), offer.getReviewReason(), offer.getCreatedAt(), offer.getUpdatedAt());
    }

    private static PublicOfferResponse publicResponse(JobOffer offer) {
        return new PublicOfferResponse(offer.getId(), offer.getAuthor().getFullName(), offer.getCategory().getId(),
                offer.getCategory().getName(), offer.getType(), offer.getTitle(), offer.getDescription(),
                offer.getResponsibilities(), offer.getMunicipality(), offer.getSalaryMin(), offer.getSalaryMax(),
                offer.getCreatedAt());
    }
}
