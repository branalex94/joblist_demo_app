package co.brandon.bolsatrabajo.applications.api;

import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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

import co.brandon.bolsatrabajo.applications.application.JobApplicationService;
import co.brandon.bolsatrabajo.applications.dto.ApplicantApplicationResponse;
import co.brandon.bolsatrabajo.applications.dto.ApplicantContactResponse;
import co.brandon.bolsatrabajo.applications.dto.CreateApplicationRequest;
import co.brandon.bolsatrabajo.applications.dto.EmployerApplicationResponse;
import co.brandon.bolsatrabajo.applications.dto.UpdateApplicationStatusRequest;
import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/applications")
public class JobApplicationController {
    static final Set<String> SORTABLE = Set.of("appliedAt", "id");

    private final JobApplicationService applications;

    public JobApplicationController(JobApplicationService applications) {
        this.applications = applications;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ApplicantApplicationResponse> apply(Authentication authentication,
            @Valid @RequestBody CreateApplicationRequest request) {
        return ApiResponse.created(applications.apply(authentication.getName(), request));
    }

    @GetMapping("/mine")
    public ApiResponse<PageResponse<ApplicantApplicationResponse>> mine(Authentication authentication,
            @RequestParam(required = false) Long offerId, Pageable pageable) {
        if (offerId != null && offerId < 1) {
            throw new ApiException(ErrorCode.INVALID_PARAMETER, ErrorCode.INVALID_PARAMETER.defaultMessage(),
                    List.of(new ApiErrorDetail("offerId", "INVALID_VALUE", "El identificador de la oferta debe ser un número positivo.")));
        }
        return ApiResponse.ok(PageResponse.of(applications.ownApplications(authentication.getName(), offerId,
                PageRequests.resolve(pageable, Sort.by(Sort.Direction.DESC, "appliedAt"), SORTABLE))));
    }

    @PatchMapping("/{applicationId}/status")
    public ApiResponse<EmployerApplicationResponse> updateStatus(Authentication authentication,
            @PathVariable long applicationId, @Valid @RequestBody UpdateApplicationStatusRequest request) {
        return ApiResponse.ok(applications.updateStatus(authentication.getName(), applicationId, request));
    }

    @GetMapping("/{applicationId}/contact")
    public ApiResponse<ApplicantContactResponse> contact(Authentication authentication,
            @PathVariable long applicationId) {
        return ApiResponse.ok(applications.applicantContact(authentication.getName(), applicationId));
    }
}
