package co.brandon.bolsatrabajo.offers.application;

import java.time.Clock;
import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.applications.application.ApplicationClosureService;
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
    private final ApplicationClosureService applicationClosure;
    private final Clock clock;

    public OfferService(JobOfferRepository offers, OfferCategoryRepository categories,
            UserAccountRepository accounts, ApplicationClosureService applicationClosure, Clock clock) {
        this.offers = offers;
        this.categories = categories;
        this.accounts = accounts;
        this.applicationClosure = applicationClosure;
        this.clock = clock;
    }

    @Transactional
    public OfferResponse create(String subject, OfferRequest request) {
        UserAccount author = findAccount(subject);
        if (!author.canPublishOffers()) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_ELIGIBLE_TO_PUBLISH);
        }
        requireEmployerForJob(author, request.type());
        requireJobForContactEmail(request);
        OfferCategory category = findActiveCategory(request.categoryId());
        validateSalaryRange(request);
        Instant now = clock.instant();
        return response(offers.save(new JobOffer(author, category, request.type(), request.title().trim(),
                request.description().trim(), request.responsibilities().trim(), request.municipality().trim(),
                request.salaryMin(), request.salaryMax(), normalize(request.address()), normalize(request.contactEmail()),
                now)));
    }

    private static void requireEmployerForJob(UserAccount author, OfferType type) {
        if (type == OfferType.JOB && !author.isEmployer()) {
            throw new ApiException(ErrorCode.VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB);
        }
    }

    private static void requireJobForContactEmail(OfferRequest request) {
        if (request.type() == OfferType.SERVICE && normalize(request.contactEmail()) != null) {
            throw new ApiException(ErrorCode.CONTACT_EMAIL_NOT_ALLOWED);
        }
    }

    @Transactional
    public OfferResponse update(String subject, long offerId, OfferRequest request) {
        UserAccount author = findAccount(subject);
        JobOffer offer = offers.findByIdAndAuthor_Id(offerId, author.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.OFFER_NOT_FOUND));
        requireEmployerForJob(author, request.type());
        requireJobForContactEmail(request);
        if (offer.getStatus() != OfferStatus.PENDING_REVIEW && offer.getStatus() != OfferStatus.ACTIVE
                && offer.getStatus() != OfferStatus.INACTIVE) {
            throw new ApiException(ErrorCode.OFFER_NOT_EDITABLE);
        }
        OfferCategory category = findActiveCategory(request.categoryId());
        validateSalaryRange(request);
        offer.update(category, request.type(), request.title().trim(), request.description().trim(),
                request.responsibilities().trim(), request.municipality().trim(), request.salaryMin(),
                request.salaryMax(), normalize(request.address()), normalize(request.contactEmail()), clock.instant());
        return response(offer);
    }

    @Transactional
    public OfferResponse close(String subject, long offerId) {
        UserAccount author = findAccount(subject);
        JobOffer offer = offers.findByIdAndAuthor_Id(offerId, author.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.OFFER_NOT_FOUND));
        try {
            offer.close(clock.instant());
        } catch (IllegalStateException exception) {
            throw new ApiException(ErrorCode.OFFER_STATE_INVALID);
        }
        // Solo se llega aquí si la oferta se cerró: sus postulaciones abiertas se cierran en la misma transacción.
        applicationClosure.closeOpenApplications(offer.getId());
        return response(offer);
    }

    @Transactional(readOnly = true)
    public Page<OfferResponse> ownOffers(String subject, Pageable pageable) {
        UserAccount author = findAccount(subject);
        return offers.findAllByAuthor_Id(author.getId(), pageable).map(OfferService::response);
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
                .orElseThrow(() -> new ApiException(ErrorCode.OFFER_NOT_FOUND));
        return publicResponse(offer);
    }

    /** Las ofertas de un estado para la administración; el estado siempre llega con valor (el controlador fija el predeterminado). */
    @Transactional(readOnly = true)
    public Page<OfferResponse> adminOffers(OfferStatus status, Pageable pageable) {
        return offers.findAllByStatus(status, pageable).map(OfferService::response);
    }

    @Transactional
    public OfferResponse review(long offerId, OfferReviewRequest request) {
        JobOffer offer = offers.findById(offerId)
                .orElseThrow(() -> new ApiException(ErrorCode.OFFER_NOT_FOUND));
        try {
            if (request.approved()) offer.approve(clock.instant());
            else {
                if (request.reason() == null || request.reason().isBlank()) {
                    throw new ApiException(ErrorCode.REJECTION_REASON_REQUIRED);
                }
                offer.reject(request.reason().trim(), clock.instant());
            }
        } catch (IllegalStateException exception) {
            throw new ApiException(ErrorCode.OFFER_STATE_INVALID);
        }
        return response(offer);
    }

    private UserAccount findAccount(String subject) {
        try {
            return accounts.findById(Long.parseLong(subject))
                    .orElseThrow(() -> new ApiException(ErrorCode.ACCOUNT_NOT_FOUND));
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
    }

    private OfferCategory findActiveCategory(Long categoryId) {
        return categories.findByIdAndActiveTrue(categoryId)
                .orElseThrow(() -> new ApiException(ErrorCode.CATEGORY_UNAVAILABLE));
    }

    private static void validateSalaryRange(OfferRequest request) {
        if (request.salaryMin() != null && request.salaryMax() != null
                && request.salaryMin().compareTo(request.salaryMax()) > 0) {
            throw new ApiException(ErrorCode.SALARY_RANGE_INVALID);
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** La oferta tal como la ve su titular o la administración; la reutiliza la moderación de ofertas. */
    public static OfferResponse response(JobOffer offer) {
        return new OfferResponse(offer.getId(), offer.getAuthor().getId(), offer.getAuthor().getFullName(),
                offer.getAuthor().getPhone(), offer.getCategory().getId(), offer.getCategory().getName(),
                offer.getType(), offer.getTitle(), offer.getDescription(), offer.getResponsibilities(),
                offer.getMunicipality(), offer.getSalaryMin(), offer.getSalaryMax(), offer.getAddress(),
                offer.getContactEmail(), offer.getStatus(), offer.getReviewReason(), offer.getCreatedAt(), offer.getUpdatedAt(),
                offer.isFlaggedForReview());
    }

    private static PublicOfferResponse publicResponse(JobOffer offer) {
        return new PublicOfferResponse(offer.getId(), offer.getAuthor().getId(), offer.getAuthor().getFullName(),
                offer.getCategory().getId(),
                offer.getCategory().getName(), offer.getType(), offer.getTitle(), offer.getDescription(),
                offer.getResponsibilities(), offer.getMunicipality(), offer.getSalaryMin(), offer.getSalaryMax(),
                offer.getContactEmail(), offer.getCreatedAt());
    }
}
