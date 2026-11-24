package co.brandon.bolsatrabajo.moderation.api;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationResponse;
import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.moderation.application.CompanyVerificationRevocationService;
import co.brandon.bolsatrabajo.moderation.dto.RevokeCompanyVerificationRequest;
import jakarta.validation.Valid;

/** Revocación de la verificación de una empresa; vive en {@code moderation} junto al servicio que la aplica. */
@RestController
@RequestMapping("/api/admin/company-verifications")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminCompanyVerificationRevocationController {
    private final CompanyVerificationRevocationService revocation;

    public AdminCompanyVerificationRevocationController(CompanyVerificationRevocationService revocation) {
        this.revocation = revocation;
    }

    @PatchMapping("/{verificationId}/revocation")
    public ApiResponse<CompanyVerificationResponse> revoke(@PathVariable long verificationId,
            Authentication authentication, @Valid @RequestBody RevokeCompanyVerificationRequest request) {
        return ApiResponse.ok(revocation.revoke(authentication.getName(), verificationId, request.reason()));
    }
}
