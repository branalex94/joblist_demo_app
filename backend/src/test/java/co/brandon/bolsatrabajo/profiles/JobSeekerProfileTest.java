package co.brandon.bolsatrabajo.profiles;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Set;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.JobSeekerProfile;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;

class JobSeekerProfileTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");

    private static JobSeekerProfile profile(ExperienceRange range, Set<SkillType> types) {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        return new JobSeekerProfile(account, "Ventas", "Dos años", "Puntual", true, true, range, types, NOW);
    }

    @Test
    void savesTheLabels() {
        JobSeekerProfile profile = profile(ExperienceRange.OVER_FIVE,
                Set.of(SkillType.CONSTRUCTION, SkillType.TECHNICAL_TRADES));

        assertThat(profile.getExperienceRange()).isEqualTo(ExperienceRange.OVER_FIVE);
        assertThat(profile.getSkillTypes()).containsExactlyInAnyOrder(SkillType.CONSTRUCTION, SkillType.TECHNICAL_TRADES);
    }

    @Test
    void replacesTheLabelsOnUpdate() {
        JobSeekerProfile profile = profile(ExperienceRange.UNDER_1, Set.of(SkillType.CONSTRUCTION, SkillType.SECURITY));

        profile.update("Ventas", "Dos años", "Puntual", true, true, ExperienceRange.ONE_TO_THREE,
                Set.of(SkillType.BEAUTY), NOW);

        assertThat(profile.getExperienceRange()).isEqualTo(ExperienceRange.ONE_TO_THREE);
        assertThat(profile.getSkillTypes()).containsExactly(SkillType.BEAUTY);
    }

    @Test
    void clearsTheLabelsWhenNoneAreGiven() {
        JobSeekerProfile profile = profile(ExperienceRange.UNDER_1, Set.of(SkillType.CONSTRUCTION));

        profile.update("Ventas", "Dos años", "Puntual", true, true, null, Set.of(), NOW);

        assertThat(profile.getExperienceRange()).isNull();
        assertThat(profile.getSkillTypes()).isEmpty();
    }

    @Test
    void keepsTheLabelsWhenTheCallerReusesTheSameSet() {
        JobSeekerProfile profile = profile(null, Set.of(SkillType.BEAUTY));

        profile.update("Ventas", "Dos años", "Puntual", true, true, null, profile.getSkillTypes(), NOW);

        assertThat(profile.getSkillTypes()).containsExactly(SkillType.BEAUTY);
    }
}
