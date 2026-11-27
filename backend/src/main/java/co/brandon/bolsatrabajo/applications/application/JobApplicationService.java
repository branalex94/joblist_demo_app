package co.brandon.bolsatrabajo.applications.application;

import java.time.Clock;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.applications.domain.JobApplication;
import co.brandon.bolsatrabajo.applications.dto.ApplicantApplicationResponse;
import co.brandon.bolsatrabajo.applications.dto.ApplicantContactResponse;
import co.brandon.bolsatrabajo.applications.dto.CreateApplicationRequest;
import co.brandon.bolsatrabajo.applications.dto.EmployerApplicationResponse;
import co.brandon.bolsatrabajo.applications.dto.UpdateApplicationStatusRequest;
import co.brandon.bolsatrabajo.applications.persistence.JobApplicationRepository;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;
import co.brandon.bolsatrabajo.auth.persistence.CompanyVerificationRepository;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.contact.WhatsAppLinkBuilder;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@Service
public class JobApplicationService {
    private final JobApplicationRepository applications;
    private final UserAccountRepository accounts;
    private final JobOfferRepository offers;
    private final CompanyVerificationRepository companyVerifications;
    private final WhatsAppLinkBuilder whatsApp;
    private final Clock clock;

    public JobApplicationService(JobApplicationRepository applications, UserAccountRepository accounts,
            JobOfferRepository offers, CompanyVerificationRepository companyVerifications, WhatsAppLinkBuilder whatsApp, Clock clock) {
        this.whatsApp = whatsApp;
        this.applications = applications;
        this.accounts = accounts;
        this.offers = offers;
        this.companyVerifications = companyVerifications;
        this.clock = clock;
    }

    @Transactional
    public ApplicantApplicationResponse apply(String subject, CreateApplicationRequest request) {
        UserAccount applicant = findApplicantWithRoles(subject);
        if (applicant.getStatus() != AccountStatus.ACTIVE || !applicant.isPhoneVerified()) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_ELIGIBLE_TO_APPLY);
        }
        JobOffer offer = offers.findById(request.offerId())
                .orElseThrow(() -> new ApiException(ErrorCode.OFFER_NOT_FOUND));
        if (offer.getStatus() != OfferStatus.ACTIVE) {
            throw new ApiException(ErrorCode.OFFER_NOT_AVAILABLE);
        }
        if (offer.getAuthor().getId().equals(applicant.getId())) {
            throw new ApiException(ErrorCode.CANNOT_APPLY_TO_OWN_OFFER);
        }
        // El rol sale de la cuenta y no del token: verificar o revocar la empresa surte efecto al instante.
        if (applicant.isEmployer()) {
            throw new ApiException(ErrorCode.EMPLOYER_CANNOT_APPLY);
        }
        if (applications.existsByOffer_IdAndApplicant_Id(offer.getId(), applicant.getId())) {
            throw new ApiException(ErrorCode.ALREADY_APPLIED);
        }

        try {
            JobApplication application = applications.save(new JobApplication(offer, applicant, clock.instant()));
            return response(application);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(ErrorCode.ALREADY_APPLIED);
        }
    }

    @Transactional(readOnly = true)
    public Page<ApplicantApplicationResponse> ownApplications(String subject, Long offerId, Pageable pageable) {
        UserAccount applicant = findApplicant(subject);
        // Dos consultas distintas: el parámetro opcional nunca llega nulo a PostgreSQL.
        Page<JobApplication> page = offerId == null
                ? applications.findAllByApplicant_Id(applicant.getId(), pageable)
                : applications.findAllByApplicant_IdAndOffer_Id(applicant.getId(), offerId, pageable);
        return page.map(JobApplicationService::response);
    }

    @Transactional(readOnly = true)
    public Page<EmployerApplicationResponse> applicationsForOffer(String subject, long offerId, Pageable pageable) {
        UserAccount owner = findApplicant(subject);
        offers.findByIdAndAuthor_Id(offerId, owner.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.OFFER_NOT_FOUND));
        boolean contactAvailable = isVerifiedEmployer(owner);
        return applications.findAllByOffer_IdAndOffer_Author_Id(offerId, owner.getId(), pageable)
                .map(application -> employerResponse(application, contactAvailable));
    }

    @Transactional
    public EmployerApplicationResponse updateStatus(String subject, long applicationId,
            UpdateApplicationStatusRequest request) {
        UserAccount owner = findApplicant(subject);
        JobApplication application = applications.findByIdAndOffer_Author_Id(applicationId, owner.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.APPLICATION_NOT_FOUND));
        try {
            application.updateStatus(request.status());
        } catch (IllegalStateException exception) {
            throw new ApiException(ErrorCode.APPLICATION_STATUS_INVALID);
        }
        return employerResponse(application, isVerifiedEmployer(owner));
    }

    @Transactional(readOnly = true)
    public ApplicantContactResponse applicantContact(String subject, long applicationId) {
        UserAccount owner = findApplicant(subject);
        if (owner.getStatus() != AccountStatus.ACTIVE || !companyVerifications.findByAccount_Id(owner.getId())
                .map(verification -> verification.getStatus() == CompanyVerificationStatus.VERIFIED).orElse(false)) {
            throw new ApiException(ErrorCode.VERIFIED_COMPANY_REQUIRED);
        }
        JobApplication application = applications.findByIdAndOffer_Author_Id(applicationId, owner.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.APPLICATION_NOT_FOUND));
        String phone = application.getApplicant().getPhone();
        return new ApplicantContactResponse(phone, whatsApp.link(phone, application.getOffer().getTitle()));
    }

    private UserAccount findApplicantWithRoles(String subject) {
        try {
            return accounts.findWithRolesById(Long.parseLong(subject))
                    .orElseThrow(() -> new ApiException(ErrorCode.ACCOUNT_NOT_FOUND));
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
    }

    private UserAccount findApplicant(String subject) {
        try {
            return accounts.findById(Long.parseLong(subject))
                    .orElseThrow(() -> new ApiException(ErrorCode.ACCOUNT_NOT_FOUND));
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
    }

    /** La postulación tal como la ve quien la hizo; es el mismo objeto al crearla y al consultarla. */
    private static ApplicantApplicationResponse response(JobApplication application) {
        return new ApplicantApplicationResponse(application.getId(), application.getOffer().getId(),
                application.getOffer().getTitle(), application.getStatus(), application.getAppliedAt());
    }

    private boolean isVerifiedEmployer(UserAccount account) {
        return account.getStatus() == AccountStatus.ACTIVE && companyVerifications.findByAccount_Id(account.getId())
                .map(verification -> verification.getStatus() == CompanyVerificationStatus.VERIFIED).orElse(false);
    }

    private static EmployerApplicationResponse employerResponse(JobApplication application, boolean contactAvailable) {
        return new EmployerApplicationResponse(application.getId(), application.getOffer().getId(),
                application.getOffer().getTitle(), application.getApplicant().getId(), application.getApplicant().getFullName(),
                application.getStatus(), application.getAppliedAt(), contactAvailable);
    }
}
