package co.brandon.bolsatrabajo.auth.application;

import java.time.Clock;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.domain.VerificationPurpose;
import co.brandon.bolsatrabajo.auth.dto.AccountResponse;
import co.brandon.bolsatrabajo.auth.dto.ConfirmPasswordRecoveryRequest;
import co.brandon.bolsatrabajo.auth.dto.LoginRequest;
import co.brandon.bolsatrabajo.auth.dto.RegisterAccountRequest;
import co.brandon.bolsatrabajo.auth.dto.RegisterAccountResponse;
import co.brandon.bolsatrabajo.auth.dto.TokenPair;
import co.brandon.bolsatrabajo.auth.dto.UpdateAccountProfileRequest;
import co.brandon.bolsatrabajo.auth.dto.VerifyPhoneRequest;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;

@Service
public class AccountAuthService {
    private final UserAccountRepository accounts;
    private final PhoneVerificationService verification;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final TokenSessionService sessions;
    private final Clock clock;

    public AccountAuthService(UserAccountRepository accounts, PhoneVerificationService verification,
            PasswordEncoder passwordEncoder, AuthenticationManager authenticationManager,
            TokenSessionService sessions, Clock clock) {
        this.accounts = accounts;
        this.verification = verification;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.sessions = sessions;
        this.clock = clock;
    }

    @Transactional
    public RegisterAccountResponse register(RegisterAccountRequest request) {
        String phone = normalizePhone(request.phone());
        if (accounts.existsByPhone(phone)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Phone is already registered");
        }
        UserAccount account = accounts.save(new UserAccount(request.fullName().trim(), phone,
                passwordEncoder.encode(request.password()), clock.instant(), request.termsAccepted()));
        verification.issue(phone, VerificationPurpose.PHONE_VERIFICATION);
        return new RegisterAccountResponse("Verification code sent", account.getStatus());
    }

    @Transactional
    public AccountResponse verifyPhone(VerifyPhoneRequest request) {
        String phone = normalizePhone(request.phone());
        UserAccount account = accounts.findByPhone(phone).orElseThrow(AccountAuthService::invalidCode);
        verification.verify(phone, VerificationPurpose.PHONE_VERIFICATION, request.code());
        account.verifyPhone(clock.instant());
        return response(account);
    }

    @Transactional
    public void resendPhoneVerification(String rawPhone) {
        String phone = normalizePhone(rawPhone);
        accounts.findByPhone(phone)
                .filter(account -> !account.isPhoneVerified())
                .ifPresent(account -> verification.issue(phone, VerificationPurpose.PHONE_VERIFICATION));
    }

    public TokenPair login(LoginRequest request) {
        String phone = normalizePhone(request.phone());
        Authentication authenticated;
        try {
            authenticated = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(phone, request.password()));
        } catch (AuthenticationException exception) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid phone or password");
        }
        UserAccount account = accounts.findByPhone(authenticated.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid phone or password"));
        if (account.getStatus() != AccountStatus.ACTIVE || !account.isPhoneVerified()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid phone or password");
        }
        return sessions.login(account.getId().toString(), account.getRoles().stream().map(AccountRole::name).toList());
    }

    @Transactional
    public void startPasswordRecovery(String rawPhone) {
        String phone = normalizePhone(rawPhone);
        accounts.findByPhone(phone).ifPresent(account -> {
            try {
                verification.issue(phone, VerificationPurpose.PASSWORD_RECOVERY);
            } catch (ResponseStatusException exception) {
                if (exception.getStatusCode().value() != HttpStatus.TOO_MANY_REQUESTS.value()) {
                    throw exception;
                }
            }
        });
    }

    @Transactional
    public void confirmPasswordRecovery(ConfirmPasswordRecoveryRequest request) {
        String phone = normalizePhone(request.phone());
        verification.verify(phone, VerificationPurpose.PASSWORD_RECOVERY, request.code());
        UserAccount account = accounts.findByPhone(phone).orElseThrow(AccountAuthService::invalidCode);
        account.changePassword(passwordEncoder.encode(request.newPassword()), clock.instant());
        sessions.revokeAll(account.getId().toString());
    }

    @Transactional(readOnly = true)
    public AccountResponse getProfile(String subject) {
        return response(findSubject(subject));
    }

    @Transactional
    public AccountResponse updateProfile(String subject, UpdateAccountProfileRequest request) {
        UserAccount account = findSubject(subject);
        account.updateProfile(request.fullName().trim(), clock.instant());
        return response(account);
    }

    private UserAccount findSubject(String subject) {
        try {
            return accounts.findById(Long.parseLong(subject))
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found"));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found");
        }
    }

    private static AccountResponse response(UserAccount account) {
        return new AccountResponse(account.getFullName(), account.getPhone(), account.isPhoneVerified(), account.getStatus());
    }

    private static String normalizePhone(String phone) {
        return phone.trim();
    }

    private static ResponseStatusException invalidCode() {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification code is invalid or expired");
    }
}
