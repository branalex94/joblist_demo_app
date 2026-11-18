package co.brandon.bolsatrabajo.applications.api;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.applications.application.JobApplicationService;
import co.brandon.bolsatrabajo.applications.dto.EmployerApplicationResponse;
import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;

@RestController
@RequestMapping("/api/offers/{offerId}/applications")
public class OfferApplicationsController {
    private final JobApplicationService applications;

    public OfferApplicationsController(JobApplicationService applications) {
        this.applications = applications;
    }

    @GetMapping
    public ApiResponse<PageResponse<EmployerApplicationResponse>> forOffer(Authentication authentication,
            @PathVariable long offerId, Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(applications.applicationsForOffer(authentication.getName(), offerId,
                PageRequests.resolve(pageable, Sort.by(Sort.Direction.DESC, "appliedAt"),
                        JobApplicationController.SORTABLE))));
    }
}
