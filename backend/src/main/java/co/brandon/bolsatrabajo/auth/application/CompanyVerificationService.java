package co.brandon.bolsatrabajo.auth.application;

import java.time.Clock;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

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
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "An active verified account is required");
        }

        var current = verifications.findByAccount_Id(account.getId()).orElse(null);
        if (current == null) {
            current = new CompanyVerification(account, request.companyName().trim(), request.taxId().trim(), clock.instant());
        } else if (current.getStatus() == CompanyVerificationStatus.VERIFIED
                || current.getStatus() == CompanyVerificationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A verification request is already active");
        } else {
            current.resubmit(request.companyName().trim(), request.taxId().trim(), clock.instant());
        }
        return response(verifications.save(current));
    }

    @Transactional(readOnly = true)
    public CompanyVerificationResponse getOwn(String subject) {
        UserAccount account = findAccount(subject);
        return verifications.findByAccount_Id(account.getId())
                .map(CompanyVerificationService::response)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Verification request not found"));
    }

    @Transactional(readOnly = true)
    public List<CompanyVerificationResponse> pendingReviewQueue() {
        return verifications.findAllByStatusOrderBySubmittedAtAsc(CompanyVerificationStatus.PENDING)
                .stream().map(CompanyVerificationService::response).toList();
    }

    @Transactional
    public CompanyVerificationResponse review(long verificationId, String reviewerId,
            ReviewCompanyVerificationRequest request) {
        CompanyVerification verification = verifications.findById(verificationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Verification request not found"));
        if (verification.getStatus() != CompanyVerificationStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only pending requests can be reviewed");
        }
        String reason = request.reason() == null ? null : request.reason().trim();
        if (!request.approved() && (reason == null || reason.isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A rejection reason is required");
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
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        }
    }

    private static CompanyVerificationResponse response(CompanyVerification verification) {
        return new CompanyVerificationResponse(verification.getId(), verification.getAccount().getId(), verification.getCompanyName(),
                verification.getTaxId(), verification.getStatus(), verification.getReviewReason(),
                verification.getSubmittedAt(), verification.getReviewedAt(), verification.getReviewedBy());
    }
}
