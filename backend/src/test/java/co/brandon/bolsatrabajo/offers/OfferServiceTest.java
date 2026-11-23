package co.brandon.bolsatrabajo.offers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.List;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;
import co.brandon.bolsatrabajo.applications.application.ApplicationClosureService;
import co.brandon.bolsatrabajo.common.error.ApiErrorAssertions;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.offers.application.OfferService;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.offers.dto.OfferRequest;
import co.brandon.bolsatrabajo.offers.dto.OfferReviewRequest;
import co.brandon.bolsatrabajo.offers.dto.PublicOfferResponse;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;
import co.brandon.bolsatrabajo.offers.persistence.OfferCategoryRepository;

@ExtendWith(MockitoExtension.class)
class OfferServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    @Mock private JobOfferRepository offers;
    @Mock private OfferCategoryRepository categories;
    @Mock private UserAccountRepository accounts;
    @Mock private ApplicationClosureService applicationClosure;
    private OfferService service;

    @BeforeEach
    void setUp() {
        service = new OfferService(offers, categories, accounts, applicationClosure, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void createsOfferForEligibleAuthorInPendingReview() {
        UserAccount author = employerAccount(42L);
        OfferCategory category = category(7L);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(categories.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(category));
        when(offers.save(any(JobOffer.class))).thenAnswer(invocation -> {
            JobOffer offer = invocation.getArgument(0);
            ReflectionTestUtils.setField(offer, "id", 88L);
            return offer;
        });

        var result = service.create("42", request("Auxiliar de ventas", new BigDecimal("1000000"), new BigDecimal("1500000")));

        assertThat(result.id()).isEqualTo(88L);
        assertThat(result.status()).isEqualTo(OfferStatus.PENDING_REVIEW);
        assertThat(result.authorId()).isEqualTo(42L);
        assertThat(result.authorPhone()).isEqualTo("+573001234567");
        assertThat(result.salaryMin()).isEqualByComparingTo("1000000");
    }

    @Test
    void editedActiveOfferReturnsToReviewAndOnlyOwnerCanEditOrClose() {
        UserAccount author = employerAccount(42L);
        JobOffer activeOffer = new JobOffer(author, category(7L), OfferType.JOB, "Auxiliar",
                "Descripción", "Responsabilidades", "Puerto Asís", null, null, null, NOW);
        activeOffer.activate(NOW);
        ReflectionTestUtils.setField(activeOffer, "id", 88L);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(offers.findByIdAndAuthor_Id(88L, 42L)).thenReturn(Optional.of(activeOffer));
        when(categories.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(category(7L)));

        var updated = service.update("42", 88L, request("Asesora de ventas", null, null));
        assertThat(updated.title()).isEqualTo("Asesora de ventas");
        assertThat(updated.status()).isEqualTo(OfferStatus.PENDING_REVIEW);

        when(offers.findByIdAndAuthor_Id(88L, 42L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.close("42", 88L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_NOT_FOUND));
    }

    @Test
    void serviceOffersNeedOnlyTheGeneralRequirementsWhileJobOffersNeedTheEmployerRole() {
        UserAccount author = activeAccount(42L);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(categories.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(category(7L)));
        when(offers.save(any(JobOffer.class))).thenAnswer(invocation -> {
            JobOffer saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 90L);
            return saved;
        });

        assertThat(service.create("42", request(OfferType.SERVICE, "Plomería", null, null)).type())
                .isEqualTo(OfferType.SERVICE);
        assertThatThrownBy(() -> service.create("42", request("Auxiliar", null, null)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB));
        verify(offers, org.mockito.Mockito.times(1)).save(any());
    }

    @Test
    void jobOffersKeepATrimmedContactEmailAndBlankOnesBecomeNull() {
        UserAccount author = employerAccount(42L);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(categories.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(category(7L)));
        when(offers.save(any(JobOffer.class))).thenAnswer(invocation -> {
            JobOffer saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 90L);
            return saved;
        });

        assertThat(service.create("42", request(OfferType.JOB, "Auxiliar", null, null, "  rrhh@empresa.co "))
                .contactEmail()).isEqualTo("rrhh@empresa.co");
        assertThat(service.create("42", request(OfferType.JOB, "Auxiliar", null, null, "   ")).contactEmail()).isNull();
        assertThat(service.create("42", request(OfferType.JOB, "Auxiliar", null, null)).contactEmail()).isNull();
    }

    @Test
    void serviceOffersRejectAContactEmailOnCreateAndUpdateButAcceptABlankOne() {
        UserAccount author = activeAccount(42L);
        JobOffer offer = new JobOffer(author, category(7L), OfferType.SERVICE, "Plomería",
                "Descripción", "Servicios", "Puerto Asís", null, null, null, NOW);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(offers.findByIdAndAuthor_Id(88L, 42L)).thenReturn(Optional.of(offer));

        assertThatThrownBy(() -> service.create("42", request(OfferType.SERVICE, "Plomería", null, null, "a@b.co")))
                .satisfies(ApiErrorAssertions.code(ErrorCode.CONTACT_EMAIL_NOT_ALLOWED));
        assertThatThrownBy(() -> service.update("42", 88L, request(OfferType.SERVICE, "Plomería", null, null, "a@b.co")))
                .satisfies(ApiErrorAssertions.code(ErrorCode.CONTACT_EMAIL_NOT_ALLOWED));
        verify(offers, never()).save(any());
        assertThat(offer.getContactEmail()).isNull();
    }

    @Test
    void ineligibleAccountGetsTheGeneralErrorBeforeTheEmployerOne() {
        UserAccount pending = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        when(accounts.findById(42L)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.create("42", request("Auxiliar", null, null)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ACCOUNT_NOT_ELIGIBLE_TO_PUBLISH));
    }

    @Test
    void authorWithoutTheEmployerRoleCannotEditToOrKeepAJobOfferButCanCloseIt() {
        UserAccount author = activeAccount(42L);
        JobOffer offer = new JobOffer(author, category(7L), OfferType.SERVICE, "Plomería",
                "Descripción", "Servicios", "Puerto Asís", null, null, null, NOW);
        offer.activate(NOW);
        ReflectionTestUtils.setField(offer, "id", 88L);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(offers.findByIdAndAuthor_Id(88L, 42L)).thenReturn(Optional.of(offer));

        assertThatThrownBy(() -> service.update("42", 88L, request("Auxiliar", null, null)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB));
        assertThat(offer.getType()).isEqualTo(OfferType.SERVICE);

        JobOffer job = new JobOffer(author, category(7L), OfferType.JOB, "Auxiliar",
                "Descripción", "Responsabilidades", "Puerto Asís", null, null, null, NOW);
        job.activate(NOW);
        ReflectionTestUtils.setField(job, "id", 89L);
        when(offers.findByIdAndAuthor_Id(89L, 42L)).thenReturn(Optional.of(job));
        assertThatThrownBy(() -> service.update("42", 89L, request("Auxiliar nuevo", null, null)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB));
        assertThat(service.close("42", 89L).status()).isEqualTo(OfferStatus.CLOSED);
    }

    @Test
    void closeOnlyWorksForActiveOfferAndPreventsRepeatedTransition() {
        UserAccount author = activeAccount(42L);
        JobOffer offer = new JobOffer(author, category(7L), OfferType.JOB, "Auxiliar",
                "Descripción", "Responsabilidades", "Puerto Asís", null, null, null, NOW);
        offer.activate(NOW);
        ReflectionTestUtils.setField(offer, "id", 88L);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(offers.findByIdAndAuthor_Id(88L, 42L)).thenReturn(Optional.of(offer));

        assertThat(service.close("42", 88L).status()).isEqualTo(OfferStatus.CLOSED);
        assertThatThrownBy(() -> service.close("42", 88L)).satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_STATE_INVALID));
    }

    @Test
    void closingAnOfferClosesItsOpenApplicationsExactlyOnce() {
        UserAccount author = activeAccount(42L);
        JobOffer offer = new JobOffer(author, category(7L), OfferType.SERVICE, "Plomería",
                "Descripción", "Servicios", "Puerto Asís", null, null, null, NOW);
        offer.activate(NOW);
        ReflectionTestUtils.setField(offer, "id", 88L);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(offers.findByIdAndAuthor_Id(88L, 42L)).thenReturn(Optional.of(offer));

        service.close("42", 88L);
        assertThatThrownBy(() -> service.close("42", 88L)).isInstanceOf(ApiException.class);

        verify(applicationClosure, times(1)).closeOpenApplications(88L);
    }

    @Test
    void anOfferThatCannotBeClosedLeavesItsApplicationsAlone() {
        UserAccount author = activeAccount(42L);
        JobOffer pending = new JobOffer(author, category(7L), OfferType.SERVICE, "Plomería",
                "Descripción", "Servicios", "Puerto Asís", null, null, null, NOW);
        ReflectionTestUtils.setField(pending, "id", 90L);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(offers.findByIdAndAuthor_Id(90L, 42L)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.close("42", 90L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_STATE_INVALID));

        verify(applicationClosure, never()).closeOpenApplications(anyLong());
    }

    @Test
    void rejectsIneligibleAuthorsInactiveCategoriesAndInvalidSalaryRanges() {
        UserAccount pending = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        when(accounts.findById(42L)).thenReturn(Optional.of(pending));
        assertThatThrownBy(() -> service.create("42", request("Auxiliar", null, null)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ACCOUNT_NOT_ELIGIBLE_TO_PUBLISH));
        verify(offers, never()).save(any());

        UserAccount active = employerAccount(42L);
        when(accounts.findById(42L)).thenReturn(Optional.of(active));
        when(categories.findByIdAndActiveTrue(7L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.create("42", request("Auxiliar", null, null)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.CATEGORY_UNAVAILABLE));

        when(categories.findByIdAndActiveTrue(7L)).thenReturn(Optional.of(category(7L)));
        assertThatThrownBy(() -> service.create("42", request("Auxiliar", new BigDecimal("20"), new BigDecimal("10"))))
                .satisfies(ApiErrorAssertions.code(ErrorCode.SALARY_RANGE_INVALID));
    }

    @Test
    void moderatorCanApproveOrRejectPendingOffersWithReason() {
        JobOffer approved = new JobOffer(activeAccount(42L), category(7L), OfferType.JOB, "Auxiliar",
                "Descripcion", "Atender clientes", "Bogota", null, null, "Calle privada", NOW);
        ReflectionTestUtils.setField(approved, "id", 88L);
        when(offers.findById(88L)).thenReturn(Optional.of(approved));
        assertThat(service.review(88L, new OfferReviewRequest(true, null)).status()).isEqualTo(OfferStatus.ACTIVE);

        JobOffer rejected = new JobOffer(activeAccount(43L), category(7L), OfferType.SERVICE, "Plomeria",
                "Descripcion", "Reparar tuberias", "Bogota", null, null, "Calle privada", NOW);
        ReflectionTestUtils.setField(rejected, "id", 89L);
        when(offers.findById(89L)).thenReturn(Optional.of(rejected));
        var result = service.review(89L, new OfferReviewRequest(false, "Información incompleta"));
        assertThat(result.status()).isEqualTo(OfferStatus.REJECTED);
        assertThat(rejected.getReviewReason()).isEqualTo("Información incompleta");
        assertThatThrownBy(() -> service.review(89L, new OfferReviewRequest(false, " ")))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REJECTION_REASON_REQUIRED));
    }

    @Test
    void publicSearchMapsActiveOffersToContactSafePagedResponses() {
        JobOffer active = new JobOffer(activeAccount(42L), category(7L), OfferType.JOB, "Auxiliar",
                "Descripcion", "Atender clientes", "Bogota", null, null, "Calle privada", NOW);
        active.activate(NOW);
        ReflectionTestUtils.setField(active, "id", 88L);
        var pageable = PageRequest.of(0, 10);
        when(offers.searchPublic("ventas", 7L, OfferType.JOB, "Bogota", pageable))
                .thenReturn(new PageImpl<>(List.of(active), pageable, 1));

        var result = service.searchPublic(" ventas ", 7L, OfferType.JOB, " Bogota ", pageable);
        PublicOfferResponse item = result.getContent().get(0);
        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(item.title()).isEqualTo("Auxiliar");
        assertThat(item.authorId()).isEqualTo(42L);
        assertThat(item.authorName()).isEqualTo("Ana Torres");
        assertThat(Arrays.stream(PublicOfferResponse.class.getRecordComponents())
                .map(component -> component.getName()).toList())
                .doesNotContain("authorPhone", "address", "reviewReason");
    }

    @Test
    void ownOffersArePagedByTheRepositoryForTheAuthorOnly() {
        UserAccount author = activeAccount(42L);
        JobOffer offer = new JobOffer(author, category(7L), OfferType.JOB, "Mensajero", "Descripción",
                "Responsabilidades", "Puerto Asís", null, null, null, NOW);
        ReflectionTestUtils.setField(offer, "id", 5L);
        var pageable = PageRequest.of(1, 5);
        when(accounts.findById(42L)).thenReturn(Optional.of(author));
        when(offers.findAllByAuthor_Id(42L, pageable)).thenReturn(new PageImpl<>(List.of(offer), pageable, 6));

        var page = service.ownOffers("42", pageable);

        assertThat(page.getTotalElements()).isEqualTo(6);
        assertThat(page.getNumber()).isEqualTo(1);
        assertThat(page.getContent()).singleElement().satisfies(item -> assertThat(item.id()).isEqualTo(5L));
    }

    @Test
    void adminOffersAreFilteredByTheRequestedStatusAndPagedByTheRepository() {
        var pageable = PageRequest.of(0, 20);
        for (OfferStatus status : OfferStatus.values()) {
            when(offers.findAllByStatus(status, pageable)).thenReturn(org.springframework.data.domain.Page.empty(pageable));

            assertThat(service.adminOffers(status, pageable).getContent()).isEmpty();

            verify(offers).findAllByStatus(status, pageable);
        }
    }

    @Test
    void adminOffersMapEachOfferToTheOwnerView() {
        UserAccount author = employerAccount(42L);
        JobOffer offer = new JobOffer(author, category(7L), OfferType.SERVICE, "Plomería", "Descripción", "Servicios",
                "Puerto Asís", null, null, null, NOW);
        offer.activate(NOW);
        ReflectionTestUtils.setField(offer, "id", 9L);
        var pageable = PageRequest.of(0, 20);
        when(offers.findAllByStatus(OfferStatus.ACTIVE, pageable)).thenReturn(new PageImpl<>(List.of(offer), pageable, 1));

        var page = service.adminOffers(OfferStatus.ACTIVE, pageable);

        assertThat(page.getContent()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(9L);
            assertThat(item.status()).isEqualTo(OfferStatus.ACTIVE);
            assertThat(item.authorName()).isEqualTo("Ana Torres");
            assertThat(item.description()).isEqualTo("Descripción");
            assertThat(item.reportedForReview()).isFalse();
        });
    }

    private static OfferRequest request(String title, BigDecimal minimum, BigDecimal maximum) {
        return request(OfferType.JOB, title, minimum, maximum);
    }

    private static OfferRequest request(OfferType type, String title, BigDecimal minimum, BigDecimal maximum) {
        return request(type, title, minimum, maximum, null);
    }

    private static OfferRequest request(OfferType type, String title, BigDecimal minimum, BigDecimal maximum,
            String contactEmail) {
        return new OfferRequest(type, 7L, title, "Descripción de la oferta", "Atender clientes",
                "Puerto Asís", minimum, maximum, null, contactEmail);
    }

    private static UserAccount employerAccount(long id) {
        UserAccount account = activeAccount(id);
        account.grantRole(AccountRole.EMPLOYER, NOW);
        return account;
    }

    private static UserAccount activeAccount(long id) {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        ReflectionTestUtils.setField(account, "id", id);
        account.verifyPhone(NOW);
        return account;
    }

    private static OfferCategory category(long id) {
        OfferCategory category = new OfferCategory("Comercio", NOW);
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }
}
