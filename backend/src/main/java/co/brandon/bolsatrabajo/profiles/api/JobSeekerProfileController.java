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
import co.brandon.bolsatrabajo.common.web.SortWhitelist;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/profiles")
public class JobSeekerProfileController {
    /** Propiedades por las que se puede ordenar la búsqueda de perfiles. */
    static final java.util.Set<String> SORTABLE = java.util.Set.of("updatedAt");

    private final JobSeekerProfileService profiles;

    public JobSeekerProfileController(JobSeekerProfileService profiles) { this.profiles = profiles; }

    @GetMapping
    public Page<PublicJobSeekerProfileResponse> search(@RequestParam(required = false) String q, Pageable pageable) {
        return profiles.search(q, SortWhitelist.require(pageable, SORTABLE));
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
