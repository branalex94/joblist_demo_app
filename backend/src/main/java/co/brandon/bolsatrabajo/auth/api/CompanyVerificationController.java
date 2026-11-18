package co.brandon.bolsatrabajo.auth.api;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.application.CompanyVerificationService;
import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationRequest;
import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationResponse;
import co.brandon.bolsatrabajo.common.web.ApiResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/me/company-verification")
public class CompanyVerificationController {
    private final CompanyVerificationService verifications;

    public CompanyVerificationController(CompanyVerificationService verifications) {
        this.verifications = verifications;
    }

    @GetMapping
    public ApiResponse<CompanyVerificationResponse> getOwn(Authentication authentication) {
        return ApiResponse.ok(verifications.getOwn(authentication.getName()));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CompanyVerificationResponse> request(Authentication authentication,
            @Valid @RequestBody CompanyVerificationRequest request) {
        return ApiResponse.created(verifications.request(authentication.getName(), request));
    }
}
