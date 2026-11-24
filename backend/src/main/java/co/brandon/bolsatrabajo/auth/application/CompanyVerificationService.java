package co.brandon.bolsatrabajo.auth.application;

import java.time.Clock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerification;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationRequest;
import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationResponse;
import co.brandon.bolsatrabajo.auth.dto.ReviewCompanyVerificationRequest;
import co.brandon.bolsatrabajo.auth.persistence.CompanyVerificationRepository;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;

@Service
public class CompanyVerificationService {
    private final CompanyVerificationRepository verifications;
    private final UserAccountRepository accounts;
    private final Clock clock;

    public CompanyVerificationService(CompanyVerificationRepository verifications,
            UserAccountRepository accounts, Clock clock) {
        this.verifications = verifications;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Transactional
    public CompanyVerificationResponse request(String subject, CompanyVerificationRequest request) {
        UserAccount account = findAccount(subject);
        if (account.getStatus() != AccountStatus.ACTIVE || !account.isPhoneVerified()) {
            throw new ApiException(ErrorCode.VERIFIED_ACCOUNT_REQUIRED);
        }

        var current = verifications.findByAccount_Id(account.getId()).orElse(null);
        if (current == null) {
            current = new CompanyVerification(account, request.companyName().trim(), request.taxId().trim(),
                    request.checkDigit().trim(), clock.instant());
        } else if (current.getStatus() == CompanyVerificationStatus.VERIFIED
                || current.getStatus() == CompanyVerificationStatus.PENDING) {
            throw new ApiException(ErrorCode.VERIFICATION_REQUEST_ACTIVE);
        } else {
            current.resubmit(request.companyName().trim(), request.taxId().trim(), request.checkDigit().trim(),
                    clock.instant());
        }
        return response(verifications.save(current));
    }

    @Transactional(readOnly = true)
    public CompanyVerificationResponse getOwn(String subject) {
        UserAccount account = findAccount(subject);
        return verifications.findByAccount_Id(account.getId())
                .map(CompanyVerificationService::response)
                .orElseThrow(() -> new ApiException(ErrorCode.VERIFICATION_REQUEST_NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public Page<CompanyVerificationResponse> pendingReviewQueue(Pageable pageable) {
        return verifications.findAllByStatus(CompanyVerificationStatus.PENDING, pageable)
                .map(CompanyVerificationService::response);
    }

    /** Las verificaciones de un estado, paginadas; el estado siempre lleva valor. */
    @Transactional(readOnly = true)
    public Page<CompanyVerificationResponse> byStatus(CompanyVerificationStatus status, Pageable pageable) {
        return verifications.findAllByStatus(status, pageable).map(CompanyVerificationService::response);
    }

    @Transactional
    public CompanyVerificationResponse review(long verificationId, String reviewerId,
            ReviewCompanyVerificationRequest request) {
        CompanyVerification verification = verifications.findById(verificationId)
                .orElseThrow(() -> new ApiException(ErrorCode.VERIFICATION_REQUEST_NOT_FOUND));
        if (verification.getStatus() != CompanyVerificationStatus.PENDING) {
            throw new ApiException(ErrorCode.VERIFICATION_REQUEST_NOT_PENDING);
        }
        String reason = request.reason() == null ? null : request.reason().trim();
        if (!request.approved() && (reason == null || reason.isBlank())) {
            throw new ApiException(ErrorCode.REJECTION_REASON_REQUIRED);
        }

        UserAccount account = verification.getAccount();
        if (request.approved()) {
            verification.approve(reviewerId, reason, clock.instant());
            account.grantRole(AccountRole.EMPLOYER, clock.instant());
        } else {
            verification.reject(reviewerId, reason, clock.instant());
            account.revokeRole(AccountRole.EMPLOYER, clock.instant());
        }
        return response(verification);
    }

    @Transactional(readOnly = true)
    public boolean isVerifiedEmployer(long accountId) {
        return verifications.findByAccount_Id(accountId)
                .map(verification -> verification.getStatus() == CompanyVerificationStatus.VERIFIED)
                .orElse(false);
    }

    private UserAccount findAccount(String subject) {
        try {
            return accounts.findById(Long.parseLong(subject))
                    .orElseThrow(() -> new ApiException(ErrorCode.ACCOUNT_NOT_FOUND));
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
    }

    public static CompanyVerificationResponse response(CompanyVerification verification) {
        return new CompanyVerificationResponse(verification.getId(), verification.getAccount().getId(),
                verification.getAccount().getFullName(), verification.getCompanyName(),
                verification.getTaxId(), verification.getCheckDigit(), verification.getStatus(), verification.getReviewReason(),
                verification.getSubmittedAt(), verification.getReviewedAt(), verification.getReviewedBy());
    }
}
