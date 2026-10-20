package co.brandon.bolsatrabajo.auth.api;

import java.util.List;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.application.CompanyVerificationService;
import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationResponse;
import co.brandon.bolsatrabajo.auth.dto.ReviewCompanyVerificationRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/company-verifications")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminCompanyVerificationController {
    private final CompanyVerificationService verifications;

    public AdminCompanyVerificationController(CompanyVerificationService verifications) {
        this.verifications = verifications;
    }

    @GetMapping("/pending")
    public List<CompanyVerificationResponse> pendingQueue() {
        return verifications.pendingReviewQueue();
    }

    @PatchMapping("/{verificationId}")
    public CompanyVerificationResponse review(@PathVariable long verificationId, Authentication authentication,
            @Valid @RequestBody ReviewCompanyVerificationRequest request) {
        return verifications.review(verificationId, authentication.getName(), request);
    }
}
