package co.brandon.bolsatrabajo.auth.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.application.AccountAuthService;
import co.brandon.bolsatrabajo.auth.application.TokenSessionService;
import co.brandon.bolsatrabajo.auth.dto.ConfirmPasswordRecoveryRequest;
import co.brandon.bolsatrabajo.auth.dto.LoginRequest;
import co.brandon.bolsatrabajo.auth.dto.MessageResponse;
import co.brandon.bolsatrabajo.auth.dto.PhoneRequest;
import co.brandon.bolsatrabajo.auth.dto.RefreshTokenRequest;
import co.brandon.bolsatrabajo.auth.dto.RegisterAccountRequest;
import co.brandon.bolsatrabajo.auth.dto.RegisterAccountResponse;
import co.brandon.bolsatrabajo.auth.dto.TokenPair;
import co.brandon.bolsatrabajo.auth.dto.VerifyPhoneRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AccountAuthService accounts;
    private final TokenSessionService sessions;

    public AuthController(AccountAuthService accounts, TokenSessionService sessions) {
        this.accounts = accounts;
        this.sessions = sessions;
    }

    @PostMapping("/register")
    public ResponseEntity<RegisterAccountResponse> register(@Valid @RequestBody RegisterAccountRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accounts.register(request));
    }

    @PostMapping("/verify-phone")
    public MessageResponse verifyPhone(@Valid @RequestBody VerifyPhoneRequest request) {
        accounts.verifyPhone(request);
        return new MessageResponse("Phone verified");
    }

    @PostMapping("/resend-verification")
    public MessageResponse resendVerification(@Valid @RequestBody PhoneRequest request) {
        accounts.resendPhoneVerification(request.phone());
        return new MessageResponse("If the account can receive a code, one has been sent");
    }

    @PostMapping("/login")
    public TokenPair login(@Valid @RequestBody LoginRequest request) {
        return accounts.login(request);
    }

    @PostMapping("/refresh")
    public TokenPair refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return sessions.refresh(request.refreshToken());
    }

    @PostMapping("/logout")
    public MessageResponse logout(@Valid @RequestBody RefreshTokenRequest request) {
        sessions.logout(request.refreshToken());
        return new MessageResponse("Session closed");
    }

    @PostMapping("/recovery")
    public MessageResponse startRecovery(@Valid @RequestBody PhoneRequest request) {
        accounts.startPasswordRecovery(request.phone());
        return new MessageResponse("If the account exists, recovery instructions have been sent");
    }

    @PostMapping("/recovery/confirm")
    public MessageResponse confirmRecovery(@Valid @RequestBody ConfirmPasswordRecoveryRequest request) {
        accounts.confirmPasswordRecovery(request);
        return new MessageResponse("Password updated");
    }
}
