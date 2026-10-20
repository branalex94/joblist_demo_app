package co.brandon.bolsatrabajo.applications.api;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.applications.application.JobApplicationService;
import co.brandon.bolsatrabajo.applications.dto.EmployerApplicationResponse;

@RestController
@RequestMapping("/api/offers/{offerId}/applications")
public class OfferApplicationsController {
    private final JobApplicationService applications;

    public OfferApplicationsController(JobApplicationService applications) { this.applications = applications; }

    @GetMapping
    public List<EmployerApplicationResponse> forOffer(Authentication authentication, @PathVariable long offerId) {
        return applications.applicationsForOffer(authentication.getName(), offerId);
    }
}
