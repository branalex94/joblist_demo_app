package co.brandon.bolsatrabajo.applications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;
import co.brandon.bolsatrabajo.common.error.ApiErrorAssertions;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.applications.application.JobApplicationService;
import co.brandon.bolsatrabajo.applications.domain.JobApplication;
import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;
import co.brandon.bolsatrabajo.applications.dto.CreateApplicationRequest;
import co.brandon.bolsatrabajo.applications.dto.UpdateApplicationStatusRequest;
import co.brandon.bolsatrabajo.applications.dto.ApplicantContactResponse;
import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;
import co.brandon.bolsatrabajo.applications.persistence.JobApplicationRepository;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerification;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.auth.persistence.CompanyVerificationRepository;
import co.brandon.bolsatrabajo.contact.WhatsAppLinkBuilder;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    @Mock private JobApplicationRepository applications;
    @Mock private UserAccountRepository accounts;
    @Mock private JobOfferRepository offers;
    @Mock private CompanyVerificationRepository companyVerifications;
    private JobApplicationService service;

    @BeforeEach
    void setUp() { service = new JobApplicationService(applications, accounts, offers, companyVerifications,
                new WhatsAppLinkBuilder("57", "Hola, te contacto por \"{title}\""), Clock.fixed(NOW, ZoneOffset.UTC)); }

    @Test
    void activeVerifiedApplicantCanApplyToActiveOffer() {
        UserAccount applicant = account(11L, true);
        JobOffer offer = activeOffer(90L, account(22L, true));
        when(accounts.findWithRolesById(11L)).thenReturn(Optional.of(applicant));
        when(offers.findById(90L)).thenReturn(Optional.of(offer));
        when(applications.existsByOffer_IdAndApplicant_Id(90L, 11L)).thenReturn(false);
        when(applications.save(any(JobApplication.class))).thenAnswer(invocation -> {
            JobApplication application = invocation.getArgument(0);
            ReflectionTestUtils.setField(application, "id", 101L);
            return application;
        });

        var response = service.apply("11", new CreateApplicationRequest(90L));

        assertThat(response.id()).isEqualTo(101L);
        assertThat(response.status()).isEqualTo(ApplicationStatus.SUBMITTED);
        assertThat(response.appliedAt()).isEqualTo(NOW);
        assertThat(response.offerTitle()).isEqualTo("Auxiliar de ventas");
    }

    @Test
    void duplicateApplicationIsRejectedWithoutCreatingAnotherRecord() {
        UserAccount applicant = account(11L, true);
        when(accounts.findWithRolesById(11L)).thenReturn(Optional.of(applicant));
        when(offers.findById(90L)).thenReturn(Optional.of(activeOffer(90L, account(22L, true))));
        when(applications.existsByOffer_IdAndApplicant_Id(90L, 11L)).thenReturn(true);

        assertConflict(() -> service.apply("11", new CreateApplicationRequest(90L)), ErrorCode.ALREADY_APPLIED);
        verify(applications, never()).save(any());
    }

    @Test
    void applicationToPendingOfferAndUnverifiedAccountAreRejected() {
        UserAccount applicant = account(11L, true);
        when(accounts.findWithRolesById(11L)).thenReturn(Optional.of(applicant));
        JobOffer pending = new JobOffer(account(22L, true), category(), OfferType.JOB, "Auxiliar",
                "Descripción", "Atender clientes", "Puerto Asís", null, null, null, NOW);
        when(offers.findById(90L)).thenReturn(Optional.of(pending));
        assertConflict(() -> service.apply("11", new CreateApplicationRequest(90L)), ErrorCode.OFFER_NOT_AVAILABLE);

        when(accounts.findWithRolesById(11L)).thenReturn(Optional.of(account(11L, false)));
        assertThatThrownBy(() -> service.apply("11", new CreateApplicationRequest(90L)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ACCOUNT_NOT_ELIGIBLE_TO_APPLY));
        verify(applications, never()).save(any());
    }

    @Test
    void employerAccountCannotApplyAndNothingIsSaved() {
        UserAccount employer = account(11L, true);
        employer.grantRole(co.brandon.bolsatrabajo.auth.domain.AccountRole.EMPLOYER, NOW);
        when(accounts.findWithRolesById(11L)).thenReturn(Optional.of(employer));
        when(offers.findById(90L)).thenReturn(Optional.of(activeOffer(90L, account(22L, true))));

        assertThatThrownBy(() -> service.apply("11", new CreateApplicationRequest(90L)))
                .satisfies(ApiErrorAssertions.code(ErrorCode.EMPLOYER_CANNOT_APPLY));
        verify(applications, never()).save(any());
    }

    @Test
    void accountsWithoutTheEmployerRoleCanApplyEvenWithModerationRoles() {
        for (var role : new co.brandon.bolsatrabajo.auth.domain.AccountRole[] {
                co.brandon.bolsatrabajo.auth.domain.AccountRole.ADMIN,
                co.brandon.bolsatrabajo.auth.domain.AccountRole.MODERATOR }) {
            UserAccount applicant = account(11L, true);
            applicant.grantRole(role, NOW);
            when(accounts.findWithRolesById(11L)).thenReturn(Optional.of(applicant));
            when(offers.findById(90L)).thenReturn(Optional.of(activeOffer(90L, account(22L, true))));
            when(applications.save(any(JobApplication.class))).thenAnswer(invocation -> {
                JobApplication saved = invocation.getArgument(0);
                ReflectionTestUtils.setField(saved, "id", 101L);
                return saved;
            });

            assertThat(service.apply("11", new CreateApplicationRequest(90L)).status())
                    .isEqualTo(ApplicationStatus.SUBMITTED);
        }
    }

    @Test
    void ownerWithEmployerRoleGetsTheOwnOfferErrorAndNotTheEmployerOne() {
        UserAccount owner = account(22L, true);
        owner.grantRole(co.brandon.bolsatrabajo.auth.domain.AccountRole.EMPLOYER, NOW);
        when(accounts.findWithRolesById(22L)).thenReturn(Optional.of(owner));
        when(offers.findById(90L)).thenReturn(Optional.of(activeOffer(90L, owner)));

        assertConflict(() -> service.apply("22", new CreateApplicationRequest(90L)), ErrorCode.CANNOT_APPLY_TO_OWN_OFFER);
        verify(applications, never()).save(any());
    }

    @Test
    void employerFacingAClosedOfferGetsTheOfferErrorFirst() {
        UserAccount employer = account(11L, true);
        employer.grantRole(co.brandon.bolsatrabajo.auth.domain.AccountRole.EMPLOYER, NOW);
        JobOffer closed = activeOffer(90L, account(22L, true));
        closed.close(NOW);
        when(accounts.findWithRolesById(11L)).thenReturn(Optional.of(employer));
        when(offers.findById(90L)).thenReturn(Optional.of(closed));

        assertConflict(() -> service.apply("11", new CreateApplicationRequest(90L)), ErrorCode.OFFER_NOT_AVAILABLE);
    }

    @Test
    void withAnOfferIdOnlyTheFilteredQueryIsUsed() {
        UserAccount applicant = account(11L, true);
        JobApplication application = new JobApplication(activeOffer(90L, account(22L, true)), applicant, NOW);
        ReflectionTestUtils.setField(application, "id", 101L);
        Pageable pageable = PageRequest.of(0, 1);
        when(accounts.findById(11L)).thenReturn(Optional.of(applicant));
        when(applications.findAllByApplicant_IdAndOffer_Id(11L, 90L, pageable))
                .thenReturn(new PageImpl<>(java.util.List.of(application), pageable, 1));

        var page = service.ownApplications("11", 90L, pageable);

        assertThat(page.getContent()).singleElement().satisfies(item -> assertThat(item.offerId()).isEqualTo(90L));
        verify(applications, never()).findAllByApplicant_Id(any(), any());
    }

    @Test
    void withoutAnOfferIdOnlyTheCompleteQueryIsUsed() {
        UserAccount applicant = account(11L, true);
        Pageable pageable = PageRequest.of(0, 20);
        when(accounts.findById(11L)).thenReturn(Optional.of(applicant));
        when(applications.findAllByApplicant_Id(11L, pageable)).thenReturn(new PageImpl<>(java.util.List.of(), pageable, 0));

        assertThat(service.ownApplications("11", null, pageable).getContent()).isEmpty();
        verify(applications, never()).findAllByApplicant_IdAndOffer_Id(any(), any(), any());
    }

    @Test
    void ownApplicationsArePagedByTheRepositoryForTheApplicantOnly() {
        UserAccount applicant = account(11L, true);
        JobApplication application = new JobApplication(activeOffer(90L, account(22L, true)), applicant, NOW);
        ReflectionTestUtils.setField(application, "id", 101L);
        Pageable pageable = PageRequest.of(1, 5);
        when(accounts.findById(11L)).thenReturn(Optional.of(applicant));
        when(applications.findAllByApplicant_Id(11L, pageable))
                .thenReturn(new PageImpl<>(java.util.List.of(application), pageable, 6));

        var page = service.ownApplications("11", null, pageable);

        assertThat(page.getTotalElements()).isEqualTo(6);
        assertThat(page.getNumber()).isEqualTo(1);
        assertThat(page.getContent()).singleElement().satisfies(item -> {
            assertThat(item.id()).isEqualTo(101L);
            assertThat(item.offerId()).isEqualTo(90L);
        });
    }

    @Test
    void offerOwnerCanReviewApplicationsButAnotherAccountCannotReadThem() {
        UserAccount owner = account(22L, true);
        UserAccount applicant = account(11L, true);
        JobOffer offer = activeOffer(90L, owner);
        CompanyVerification verifiedCompany = new CompanyVerification(owner, "Comercial ABC", "900123", "7", NOW);
        verifiedCompany.approve("1", null, NOW);
        JobApplication application = new JobApplication(offer, applicant, NOW);
        ReflectionTestUtils.setField(application, "id", 101L);
        when(accounts.findById(22L)).thenReturn(Optional.of(owner));
        when(companyVerifications.findByAccount_Id(22L)).thenReturn(Optional.of(verifiedCompany));
        when(offers.findByIdAndAuthor_Id(90L, 22L)).thenReturn(Optional.of(offer));
        Pageable pageable = PageRequest.of(0, 20);
        when(applications.findAllByOffer_IdAndOffer_Author_Id(90L, 22L, pageable))
                .thenReturn(new PageImpl<>(java.util.List.of(application), pageable, 1));

        var page = service.applicationsForOffer("22", 90L, pageable);
        var result = page.getContent();
        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(result).hasSize(1);
        assertThat(result.get(0).applicantId()).isEqualTo(11L);
        assertThat(result.get(0).applicantName()).isEqualTo("Ana Torres");
        assertThat(result.get(0).contactAvailable()).isTrue();
        assertThat(java.util.Arrays.stream(result.get(0).getClass().getRecordComponents())
                .map(component -> component.getName()).toList()).doesNotContain("applicantPhone", "phone");

        when(accounts.findById(33L)).thenReturn(Optional.of(account(33L, true)));
        when(offers.findByIdAndAuthor_Id(90L, 33L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.applicationsForOffer("33", 90L, pageable))
                .satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_NOT_FOUND));
        verify(applications, never()).findAllByOffer_IdAndOffer_Author_Id(90L, 33L, pageable);
    }

    @Test
    void offerOwnerCanAdvanceApplicationStatusOnce() {
        UserAccount owner = account(22L, true);
        JobOffer offer = activeOffer(90L, owner);
        JobApplication application = new JobApplication(offer, account(11L, true), NOW);
        ReflectionTestUtils.setField(application, "id", 101L);
        when(accounts.findById(22L)).thenReturn(Optional.of(owner));
        when(applications.findByIdAndOffer_Author_Id(101L, 22L)).thenReturn(Optional.of(application));

        assertThat(service.updateStatus("22", 101L,
                new UpdateApplicationStatusRequest(ApplicationStatus.IN_REVIEW)).status())
                .isEqualTo(ApplicationStatus.IN_REVIEW);
        assertThat(service.updateStatus("22", 101L,
                new UpdateApplicationStatusRequest(ApplicationStatus.ACCEPTED)).status())
                .isEqualTo(ApplicationStatus.ACCEPTED);
        assertConflict(() -> service.updateStatus("22", 101L,
                new UpdateApplicationStatusRequest(ApplicationStatus.REJECTED)),
                ErrorCode.APPLICATION_STATUS_INVALID);
    }

    @Test
    void onlyVerifiedOwnerCanRetrieveApplicantPhoneForAnExistingApplication() {
        UserAccount owner = account(22L, true);
        UserAccount applicant = account(11L, true);
        JobOffer offer = activeOffer(90L, owner);
        JobApplication application = new JobApplication(offer, applicant, NOW);
        ReflectionTestUtils.setField(application, "id", 101L);
        CompanyVerification verification = new CompanyVerification(owner, "Comercial ABC", "900123", "7", NOW);
        verification.approve("1", null, NOW);
        when(accounts.findById(22L)).thenReturn(Optional.of(owner));
        when(companyVerifications.findByAccount_Id(22L)).thenReturn(Optional.of(verification));
        when(applications.findByIdAndOffer_Author_Id(101L, 22L)).thenReturn(Optional.of(application));

        ApplicantContactResponse contact = service.applicantContact("22", 101L);
        assertThat(contact.phone()).isEqualTo("+573001234567");
        assertThat(java.util.Arrays.stream(contact.getClass().getRecordComponents())
                .map(component -> component.getName()).toList()).containsExactly("phone", "whatsappUrl");
        assertThat(contact.whatsappUrl()).startsWith("https://wa.me/573001234567?text=")
                .contains(java.net.URLEncoder.encode(offer.getTitle(), java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20"));

        CompanyVerification pending = new CompanyVerification(owner, "Comercial ABC", "900123", "7", NOW);
        when(companyVerifications.findByAccount_Id(22L)).thenReturn(Optional.of(pending));
        assertThatThrownBy(() -> service.applicantContact("22", 101L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFIED_COMPANY_REQUIRED));

        verification.approve("1", null, NOW);
        when(companyVerifications.findByAccount_Id(22L)).thenReturn(Optional.of(verification));
        when(applications.findByIdAndOffer_Author_Id(202L, 22L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.applicantContact("22", 202L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.APPLICATION_NOT_FOUND));

        UserAccount otherOwner = account(33L, true);
        CompanyVerification otherVerification = new CompanyVerification(otherOwner, "Otra empresa", "900456", "7", NOW);
        otherVerification.approve("1", null, NOW);
        when(accounts.findById(33L)).thenReturn(Optional.of(otherOwner));
        when(companyVerifications.findByAccount_Id(33L)).thenReturn(Optional.of(otherVerification));
        when(applications.findByIdAndOffer_Author_Id(101L, 33L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.applicantContact("33", 101L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.APPLICATION_NOT_FOUND));
    }

    private static void assertConflict(Runnable action, ErrorCode code) {
        assertThatThrownBy(action::run).satisfies(ApiErrorAssertions.code(code));
    }

    private static UserAccount account(long id, boolean verified) {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        ReflectionTestUtils.setField(account, "id", id);
        if (verified) account.verifyPhone(NOW);
        return account;
    }

    private static OfferCategory category() {
        OfferCategory category = new OfferCategory("Comercio", NOW);
        ReflectionTestUtils.setField(category, "id", 7L);
        return category;
    }

    private static JobOffer activeOffer(long id, UserAccount owner) {
        JobOffer offer = new JobOffer(owner, category(), OfferType.JOB, "Auxiliar de ventas",
                "Descripción", "Atender clientes", "Puerto Asís", null, null, null, NOW);
        offer.activate(NOW);
        ReflectionTestUtils.setField(offer, "id", id);
        return offer;
    }
}
