package co.brandon.bolsatrabajo.auth.api;

import java.util.List;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.application.CompanyVerificationService;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;
import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationResponse;
import co.brandon.bolsatrabajo.auth.dto.ReviewCompanyVerificationRequest;
import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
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

    /**
     * Las verificaciones de un estado ({@code PENDING} por defecto), de la más antigua a la más reciente. El estado se
     * resuelve a enum aquí, de modo que la consulta nunca recibe un valor opcional ni desconocido.
     */
    @GetMapping
    public ApiResponse<PageResponse<CompanyVerificationResponse>> byStatus(
            @RequestParam(required = false) String status, Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(verifications.byStatus(parseStatus(status),
                PageRequests.resolve(pageable, DEFAULT_SORT, SORTABLE))));
    }

    private static CompanyVerificationStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return CompanyVerificationStatus.PENDING;
        }
        try {
            return CompanyVerificationStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException unknown) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER, ErrorCode.INVALID_PARAMETER.defaultMessage(),
                    List.of(new ApiErrorDetail("status", "INVALID_VALUE", "El estado debe ser uno de: PENDING, "
                            + "VERIFIED, REJECTED o REVOKED.")));
        }
    }

    @PatchMapping("/{verificationId}")
    public ApiResponse<CompanyVerificationResponse> review(@PathVariable long verificationId,
            Authentication authentication, @Valid @RequestBody ReviewCompanyVerificationRequest request) {
        return ApiResponse.ok(verifications.review(verificationId, authentication.getName(), request));
    }
}
