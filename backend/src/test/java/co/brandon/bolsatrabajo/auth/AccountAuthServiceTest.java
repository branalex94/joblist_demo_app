package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.application.AccountAuthService;
import co.brandon.bolsatrabajo.auth.application.PhoneVerificationService;
import co.brandon.bolsatrabajo.auth.application.TokenSessionService;
import co.brandon.bolsatrabajo.auth.dto.LoginRequest;
import co.brandon.bolsatrabajo.auth.dto.RegisterAccountRequest;
import co.brandon.bolsatrabajo.auth.dto.RegisterAccountResponse;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.VerificationPurpose;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;

@ExtendWith(MockitoExtension.class)
class AccountAuthServiceTest {
    @Mock private UserAccountRepository accounts;
    @Mock private PhoneVerificationService verification;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private TokenSessionService sessions;
    private AccountAuthService service;

    @BeforeEach
    void setUp() {
        service = new AccountAuthService(accounts, verification, passwordEncoder, authenticationManager,
                sessions, Clock.fixed(Instant.parse("2026-10-20T12:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void loginReturnsTheSameUnauthorizedErrorForInvalidCredentials() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad credentials"));

        assertThatThrownBy(() -> service.login(new LoginRequest("+573001234567", "incorrect-password")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        error -> org.assertj.core.api.Assertions.assertThat(error.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
        verify(accounts, never()).findByPhone("+573001234567");
        verify(sessions, never()).login(any());
    }

    @Test
    void registrationStoresAHashAndStartsPhoneVerification() {
        when(accounts.existsByPhone("+573001234567")).thenReturn(false);
        when(passwordEncoder.encode("long-and-strong-password")).thenReturn("bcrypt-hash");
        when(accounts.save(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount account = invocation.getArgument(0);
            ReflectionTestUtils.setField(account, "id", 42L);
            return account;
        });

        RegisterAccountResponse response = service.register(new RegisterAccountRequest(
                "  Ana Torres  ", "+573001234567", "long-and-strong-password", true));

        org.assertj.core.api.Assertions.assertThat(response.status()).isEqualTo(AccountStatus.PENDING_VERIFICATION);
        verify(accounts).save(org.mockito.ArgumentMatchers.argThat(account ->
                account.getFullName().equals("Ana Torres")
                        && account.getPasswordHash().equals("bcrypt-hash")
                        && !account.isPhoneVerified()));
        verify(verification).issue("+573001234567", VerificationPurpose.PHONE_VERIFICATION);
    }
}
