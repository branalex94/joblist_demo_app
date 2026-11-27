package co.brandon.bolsatrabajo.moderation.api;

import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.moderation.dto.ModerationActionRequest;
import co.brandon.bolsatrabajo.moderation.dto.ModerationActionResponse;
import co.brandon.bolsatrabajo.moderation.dto.ModerationAppealResponse;
import co.brandon.bolsatrabajo.moderation.dto.ModerationDecisionRequest;
import co.brandon.bolsatrabajo.moderation.dto.ReportManagementResponse;
import co.brandon.bolsatrabajo.moderation.dto.ReportResolutionRequest;
import co.brandon.bolsatrabajo.moderation.dto.SuspendAccountRequest;
import co.brandon.bolsatrabajo.offers.dto.OfferResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminModerationController {
    /** Acciones de moderación de ofertas que acepta {@code PATCH /offers/{id}/moderation}. */
    static final Set<String> OFFER_ACTIONS = Set.of("APPROVE", "REJECT", "HIDE", "RESTORE", "CLOSE");

    private static final Sort OLDEST_FIRST = Sort.by("createdAt");
    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "createdAt");

    private final ModerationService moderation;

    public AdminModerationController(ModerationService moderation) {
        this.moderation = moderation;
    }

    @PatchMapping("/offers/{id}/moderation")
    public ApiResponse<OfferResponse> moderateOffer(Authentication auth, @PathVariable long id,
            @RequestParam String action, @Valid @RequestBody ModerationActionRequest request) {
        String normalized = action.toUpperCase();
        if (!OFFER_ACTIONS.contains(normalized)) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER, ErrorCode.INVALID_PARAMETER.defaultMessage(),
                    List.of(new ApiErrorDetail("action", "INVALID_VALUE",
                            "La acción debe ser una de: " + String.join(", ", OFFER_ACTIONS.stream().sorted().toList()) + ".")));
        }
        return ApiResponse.ok(moderation.moderateOffer(auth.getName(), id, normalized, request.reason()));
    }

    @PatchMapping("/accounts/{id}/suspension")
    public ApiResponse<AccountManagementResponse> suspend(Authentication auth, @PathVariable long id,
            @Valid @RequestBody SuspendAccountRequest request) {
        return ApiResponse.ok(moderation.suspendAccount(auth.getName(), id, request.suspendedUntil(),
                request.reason()));
    }

    @PatchMapping("/accounts/{id}/restore")
    public ApiResponse<AccountManagementResponse> restore(Authentication auth, @PathVariable long id,
            @Valid @RequestBody ModerationActionRequest request) {
        return ApiResponse.ok(moderation.restoreAccount(auth.getName(), id, request.reason()));
    }

    /** Una advertencia es un registro nuevo (una cuenta puede tener muchas): responde 201 con la acción registrada. */
    @PostMapping("/accounts/{id}/warnings")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ModerationActionResponse> warn(Authentication auth, @PathVariable long id,
            @Valid @RequestBody ModerationActionRequest request) {
        return ApiResponse.created(moderation.warnAccount(auth.getName(), id, request.reason()));
    }

    @PatchMapping("/reports/{id}/resolution")
    public ApiResponse<ReportManagementResponse> resolveReport(Authentication auth, @PathVariable long id,
            @Valid @RequestBody ReportResolutionRequest request) {
        return ApiResponse.ok(moderation.resolveReport(auth.getName(), id, request.decision().toUpperCase(),
                request.reason(), request.action(), request.suspendedUntil()));
    }

    @GetMapping("/appeals/queue")
    public ApiResponse<PageResponse<ModerationAppealResponse>> appeals(Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(moderation.appealQueue(PageRequests.resolve(pageable, OLDEST_FIRST))));
    }

    @GetMapping("/reports")
    public ApiResponse<PageResponse<ReportManagementResponse>> reports(Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(moderation.reportQueue(PageRequests.resolve(pageable, OLDEST_FIRST))));
    }

    @GetMapping("/actions")
    public ApiResponse<PageResponse<ModerationActionResponse>> actions(Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(moderation.actionHistory(PageRequests.resolve(pageable, NEWEST_FIRST))));
    }

    @PatchMapping("/appeals/{id}/resolution")
    public ApiResponse<ModerationAppealResponse> resolveAppeal(Authentication auth, @PathVariable long id,
            @Valid @RequestBody ModerationDecisionRequest request) {
        return ApiResponse.ok(moderation.resolveAppeal(auth.getName(), id, request.decision().toUpperCase(),
                request.reason()));
    }
}
