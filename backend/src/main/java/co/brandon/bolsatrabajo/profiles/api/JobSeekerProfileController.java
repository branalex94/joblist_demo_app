package co.brandon.bolsatrabajo.profiles.api;

import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.profiles.application.JobSeekerProfileService;
import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;
import co.brandon.bolsatrabajo.profiles.dto.JobSeekerProfileResponse;
import co.brandon.bolsatrabajo.profiles.dto.PublicJobSeekerProfileResponse;
import co.brandon.bolsatrabajo.profiles.dto.SaveJobSeekerProfileRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/profiles")
public class JobSeekerProfileController {
    /** Propiedades por las que se puede ordenar la búsqueda de perfiles. */
    static final Set<String> SORTABLE = Set.of("updatedAt");

    private final JobSeekerProfileService profiles;

    public JobSeekerProfileController(JobSeekerProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping
    public ApiResponse<PageResponse<PublicJobSeekerProfileResponse>> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) List<ExperienceRange> experienceRanges,
            @RequestParam(required = false) List<SkillType> skillTypes, Pageable pageable) {
        // Orden por defecto: actualización descendente con id de desempate; la consulta no fija un orden propio
        // para que el sort pedido (lista blanca SORTABLE) se respete.
        return ApiResponse.ok(PageResponse.of(profiles.search(q, experienceRanges, skillTypes,
                PageRequests.resolve(pageable, Sort.by(Sort.Direction.DESC, "updatedAt"), SORTABLE))));
    }

    @GetMapping("/me")
    public ApiResponse<JobSeekerProfileResponse> me(Authentication authentication) {
        return ApiResponse.ok(profiles.ownProfile(authentication.getName()));
    }

    @PutMapping("/me")
    public ApiResponse<JobSeekerProfileResponse> save(Authentication authentication,
            @Valid @RequestBody SaveJobSeekerProfileRequest request) {
        return ApiResponse.ok(profiles.save(authentication.getName(), request));
    }
}
