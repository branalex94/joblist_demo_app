package co.brandon.bolsatrabajo.applications.application;

import java.time.Clock;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.applications.domain.JobApplication;
import co.brandon.bolsatrabajo.applications.dto.ApplicationResponse;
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
    private final Clock clock;

    public JobApplicationService(JobApplicationRepository applications, UserAccountRepository accounts,
            JobOfferRepository offers, CompanyVerificationRepository companyVerifications, Clock clock) {
        this.applications = applications;
        this.accounts = accounts;
        this.offers = offers;
        this.companyVerifications = companyVerifications;
        this.clock = clock;
    }

    @Transactional
    public ApplicationResponse apply(String subject, CreateApplicationRequest request) {
        UserAccount applicant = findApplicant(subject);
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
    public List<ApplicantApplicationResponse> ownApplications(String subject) {
        UserAccount applicant = findApplicant(subject);
        return applications.findAllByApplicant_IdOrderByAppliedAtDesc(applicant.getId()).stream()
                .map(JobApplicationService::applicantResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<EmployerApplicationResponse> applicationsForOffer(String subject, long offerId) {
        UserAccount owner = findApplicant(subject);
        offers.findByIdAndAuthor_Id(offerId, owner.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.OFFER_NOT_FOUND));
        boolean contactAvailable = isVerifiedEmployer(owner);
        return applications.findAllByOffer_IdAndOffer_Author_IdOrderByAppliedAtDesc(offerId, owner.getId()).stream()
                .map(application -> employerResponse(application, contactAvailable)).toList();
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
        return new ApplicantContactResponse(application.getApplicant().getPhone());
    }

    private UserAccount findApplicant(String subject) {
        try {
            return accounts.findById(Long.parseLong(subject))
                    .orElseThrow(() -> new ApiException(ErrorCode.ACCOUNT_NOT_FOUND));
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
    }

    private static ApplicationResponse response(JobApplication application) {
        return new ApplicationResponse(application.getId(), application.getOffer().getId(),
                application.getOffer().getTitle(), application.getStatus(), application.getAppliedAt());
    }

    private static ApplicantApplicationResponse applicantResponse(JobApplication application) {
        return new ApplicantApplicationResponse(application.getId(), application.getOffer().getId(),
                application.getOffer().getTitle(), application.getStatus(), application.getAppliedAt());
    }

    private boolean isVerifiedEmployer(UserAccount account) {
        return account.getStatus() == AccountStatus.ACTIVE && companyVerifications.findByAccount_Id(account.getId())
                .map(verification -> verification.getStatus() == CompanyVerificationStatus.VERIFIED).orElse(false);
    }

    private static EmployerApplicationResponse employerResponse(JobApplication application, boolean contactAvailable) {
        return new EmployerApplicationResponse(application.getId(), application.getOffer().getId(),
                application.getOffer().getTitle(), application.getApplicant().getFullName(),
                application.getStatus(), application.getAppliedAt(), contactAvailable);
    }
}
