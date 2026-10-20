package co.brandon.bolsatrabajo.profiles.api;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.profiles.application.JobSeekerProfileService;
import co.brandon.bolsatrabajo.profiles.dto.JobSeekerProfileResponse;
import co.brandon.bolsatrabajo.profiles.dto.PublicJobSeekerProfileResponse;
import co.brandon.bolsatrabajo.profiles.dto.SaveJobSeekerProfileRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/profiles")
public class JobSeekerProfileController {
    private final JobSeekerProfileService profiles;

    public JobSeekerProfileController(JobSeekerProfileService profiles) { this.profiles = profiles; }

    @GetMapping
    public Page<PublicJobSeekerProfileResponse> search(@RequestParam(required = false) String q, Pageable pageable) {
        return profiles.search(q, pageable);
    }

    @GetMapping("/me")
    public JobSeekerProfileResponse me(Authentication authentication) {
        return profiles.ownProfile(authentication.getName());
    }

    @PutMapping("/me")
    public JobSeekerProfileResponse save(Authentication authentication,
            @Valid @RequestBody SaveJobSeekerProfileRequest request) {
        return profiles.save(authentication.getName(), request);
    }
}
