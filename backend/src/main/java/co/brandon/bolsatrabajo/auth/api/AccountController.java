package co.brandon.bolsatrabajo.auth.api;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.application.AccountAuthService;
import co.brandon.bolsatrabajo.auth.dto.AccountResponse;
import co.brandon.bolsatrabajo.auth.dto.UpdateAccountProfileRequest;
import co.brandon.bolsatrabajo.common.web.ApiResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/me")
public class AccountController {
    private final AccountAuthService accounts;

    public AccountController(AccountAuthService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public ApiResponse<AccountResponse> currentProfile(Authentication authentication) {
        return ApiResponse.ok(accounts.getProfile(authentication.getName()));
    }

    @PatchMapping
    public ApiResponse<AccountResponse> updateProfile(Authentication authentication,
            @Valid @RequestBody UpdateAccountProfileRequest request) {
        return ApiResponse.ok(accounts.updateProfile(authentication.getName(), request));
    }
}
