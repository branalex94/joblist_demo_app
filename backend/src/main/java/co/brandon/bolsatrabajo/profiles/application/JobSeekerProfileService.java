package co.brandon.bolsatrabajo.profiles.application;

import java.time.Clock;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.profiles.domain.JobSeekerProfile;
import co.brandon.bolsatrabajo.profiles.dto.JobSeekerProfileResponse;
import co.brandon.bolsatrabajo.profiles.dto.PublicJobSeekerProfileResponse;
import co.brandon.bolsatrabajo.profiles.dto.SaveJobSeekerProfileRequest;
import co.brandon.bolsatrabajo.profiles.persistence.JobSeekerProfileRepository;

@Service
public class JobSeekerProfileService {
    private final JobSeekerProfileRepository profiles;
    private final UserAccountRepository accounts;
    private final Clock clock;

    public JobSeekerProfileService(JobSeekerProfileRepository profiles, UserAccountRepository accounts, Clock clock) {
        this.profiles = profiles;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public JobSeekerProfileResponse ownProfile(String subject) {
        UserAccount account = findAccount(subject);
        return profiles.findByAccount_Id(account.getId()).map(JobSeekerProfileService::ownerResponse).orElse(null);
    }

    @Transactional
    public JobSeekerProfileResponse save(String subject, SaveJobSeekerProfileRequest request) {
        UserAccount account = findAccount(subject);
        JobSeekerProfile profile = profiles.findByAccount_Id(account.getId()).orElseGet(() ->
                new JobSeekerProfile(account, clean(request.skills()), clean(request.experience()),
                        clean(request.bio()), request.available(), request.publiclyVisible(), clock.instant()));
        profile.update(clean(request.skills()), clean(request.experience()), clean(request.bio()),
                request.available(), request.publiclyVisible(), clock.instant());
        return ownerResponse(profiles.save(profile));
    }

    @Transactional(readOnly = true)
    public Page<PublicJobSeekerProfileResponse> search(String text, Pageable pageable) {
        return profiles.searchAvailable(searchText(text), pageable).map(profile ->
                new PublicJobSeekerProfileResponse(displayName(profile.getAccount().getFullName()), profile.getSkills(),
                        profile.getExperience(), profile.getBio(), profile.getUpdatedAt()));
    }

    private UserAccount findAccount(String subject) {
        try {
            return accounts.findById(Long.parseLong(subject))
                    .orElseThrow(() -> new ApiException(ErrorCode.ACCOUNT_NOT_FOUND));
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
    }

    private static String clean(String value) { return value.trim(); }
    /**
     * Texto de búsqueda opcional: ausente, vacío o en blanco es {@code ""}, nunca {@code null}. PostgreSQL recibe un
     * parámetro nulo sin tipo (bytea) y rechaza {@code lower(bytea)}; la consulta lo compara con {@code ''}.
     */
    /**
     * Nombre que ve quien busca perfiles: el primer nombre y la inicial de la segunda palabra («Carlos M.»), para
     * que la búsqueda no revele la identidad completa. No distingue nombres compuestos de apellidos.
     */
    public static String displayName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "";
        }
        String[] words = fullName.trim().split("\\s+");
        if (words.length == 1) {
            return words[0];
        }
        return words[0] + " " + words[1].substring(0, words[1].offsetByCodePoints(0, 1)).toUpperCase() + ".";
    }

    private static String searchText(String value) { return value == null ? "" : value.trim(); }

    private static JobSeekerProfileResponse ownerResponse(JobSeekerProfile profile) {
        return new JobSeekerProfileResponse(profile.getAccount().getFullName(), profile.getSkills(),
                profile.getExperience(), profile.getBio(), profile.isAvailable(), profile.isPubliclyVisible(),
                profile.getUpdatedAt());
    }
}
