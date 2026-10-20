package co.brandon.bolsatrabajo.applications.api;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.applications.application.JobApplicationService;
import co.brandon.bolsatrabajo.applications.dto.ApplicationResponse;
import co.brandon.bolsatrabajo.applications.dto.CreateApplicationRequest;
import co.brandon.bolsatrabajo.applications.dto.ApplicantApplicationResponse;
import co.brandon.bolsatrabajo.applications.dto.EmployerApplicationResponse;
import co.brandon.bolsatrabajo.applications.dto.ApplicantContactResponse;
import co.brandon.bolsatrabajo.applications.dto.UpdateApplicationStatusRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/applications")
public class JobApplicationController {
    private final JobApplicationService applications;

    public JobApplicationController(JobApplicationService applications) { this.applications = applications; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse apply(Authentication authentication,
            @Valid @RequestBody CreateApplicationRequest request) {
        return applications.apply(authentication.getName(), request);
    }

    @GetMapping("/mine")
    public java.util.List<ApplicantApplicationResponse> mine(Authentication authentication) {
        return applications.ownApplications(authentication.getName());
    }

    @PatchMapping("/{applicationId}/status")
    public EmployerApplicationResponse updateStatus(Authentication authentication,
            @PathVariable long applicationId, @Valid @RequestBody UpdateApplicationStatusRequest request) {
        return applications.updateStatus(authentication.getName(), applicationId, request);
    }

    @GetMapping("/{applicationId}/contact")
    public ApplicantContactResponse contact(Authentication authentication, @PathVariable long applicationId) {
        return applications.applicantContact(authentication.getName(), applicationId);
    }
}
