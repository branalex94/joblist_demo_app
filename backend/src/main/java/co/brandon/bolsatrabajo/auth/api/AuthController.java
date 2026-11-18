package co.brandon.bolsatrabajo.auth.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.application.AccountAuthService;
import co.brandon.bolsatrabajo.auth.application.TokenSessionService;
import co.brandon.bolsatrabajo.auth.dto.ConfirmPasswordRecoveryRequest;
import co.brandon.bolsatrabajo.auth.dto.LoginRequest;
import co.brandon.bolsatrabajo.auth.dto.PhoneRequest;
import co.brandon.bolsatrabajo.auth.dto.RefreshTokenRequest;
import co.brandon.bolsatrabajo.auth.dto.RegisterAccountRequest;
import co.brandon.bolsatrabajo.auth.dto.RegisterAccountResponse;
import co.brandon.bolsatrabajo.auth.dto.TokenPair;
import co.brandon.bolsatrabajo.auth.dto.VerifyPhoneRequest;
import co.brandon.bolsatrabajo.common.web.ApiResponse;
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
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RegisterAccountResponse> register(@Valid @RequestBody RegisterAccountRequest request) {
        return ApiResponse.ok(accounts.register(request), "Cuenta creada. Se envió un código de verificación.");
    }

    @PostMapping("/verify-phone")
    public ApiResponse<Void> verifyPhone(@Valid @RequestBody VerifyPhoneRequest request) {
        accounts.verifyPhone(request);
        return ApiResponse.ok(null, "Teléfono verificado.");
    }

    @PostMapping("/resend-verification")
    public ApiResponse<Void> resendVerification(@Valid @RequestBody PhoneRequest request) {
        accounts.resendPhoneVerification(request.phone());
        return ApiResponse.ok(null, "Si la cuenta puede recibir un código, se envió uno.");
    }

    @PostMapping("/login")
    public ApiResponse<TokenPair> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok(accounts.login(request), "Sesión iniciada.");
    }

    @PostMapping("/refresh")
    public ApiResponse<TokenPair> refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return ApiResponse.ok(sessions.refresh(request.refreshToken()), "Sesión renovada.");
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@Valid @RequestBody RefreshTokenRequest request) {
        sessions.logout(request.refreshToken());
        return ApiResponse.ok(null, "Sesión cerrada.");
    }

    @PostMapping("/recovery")
    public ApiResponse<Void> startRecovery(@Valid @RequestBody PhoneRequest request) {
        accounts.startPasswordRecovery(request.phone());
        return ApiResponse.ok(null, "Si la cuenta existe, se enviaron las instrucciones de recuperación.");
    }

    @PostMapping("/recovery/confirm")
    public ApiResponse<Void> confirmRecovery(@Valid @RequestBody ConfirmPasswordRecoveryRequest request) {
        accounts.confirmPasswordRecovery(request);
        return ApiResponse.ok(null, "Contraseña actualizada.");
    }
}
