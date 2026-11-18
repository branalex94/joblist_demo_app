package co.brandon.bolsatrabajo.auth.api;

import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin/company-verifications")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminCompanyVerificationController {
    private static final Sort DEFAULT_SORT = Sort.by("submittedAt");
    private static final Set<String> SORTABLE = Set.of("submittedAt", "id");

    private final CompanyVerificationService verifications;

    public AdminCompanyVerificationController(CompanyVerificationService verifications) {
        this.verifications = verifications;
    }

    @GetMapping("/pending")
    public ApiResponse<PageResponse<CompanyVerificationResponse>> pendingQueue(Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(
                verifications.pendingReviewQueue(PageRequests.resolve(pageable, DEFAULT_SORT, SORTABLE))));
    }

    @PatchMapping("/{verificationId}")
    public ApiResponse<CompanyVerificationResponse> review(@PathVariable long verificationId,
            Authentication authentication, @Valid @RequestBody ReviewCompanyVerificationRequest request) {
        return ApiResponse.ok(verifications.review(verificationId, authentication.getName(), request));
    }
}
