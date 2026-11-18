package co.brandon.bolsatrabajo.profiles;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;
import co.brandon.bolsatrabajo.profiles.dto.SaveJobSeekerProfileRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;

class SaveJobSeekerProfileRequestTest {
    private static ValidatorFactory factory;

    @BeforeAll
    static void start() { factory = Validation.buildDefaultValidatorFactory(); }

    @AfterAll
    static void stop() { factory.close(); }

    private static List<String> invalidFields(ExperienceRange range, Set<SkillType> types) {
        var request = new SaveJobSeekerProfileRequest("Ventas", "Dos años", "Puntual", true, true, range, types);
        return factory.getValidator().validate(request).stream()
                .map(ConstraintViolation::getPropertyPath).map(Object::toString).distinct().toList();
    }

    private static Set<SkillType> types(SkillType... values) { return new LinkedHashSet<>(List.of(values)); }

    @Test
    void oneToThreeTypesWithoutARangeAreValid() {
        assertThat(invalidFields(null, types(SkillType.CONSTRUCTION))).isEmpty();
        assertThat(invalidFields(ExperienceRange.OVER_FIVE,
                types(SkillType.CONSTRUCTION, SkillType.BEAUTY, SkillType.SECURITY))).isEmpty();
    }

    @Test
    void noneAloneIsValid() {
        assertThat(invalidFields(null, types(SkillType.NONE))).isEmpty();
    }

    @Test
    void noneTogetherWithAnotherTypeIsRejectedOnSkillTypes() {
        assertThat(invalidFields(null, types(SkillType.NONE, SkillType.BEAUTY))).containsExactly("skillTypes");
    }

    @Test
    void missingOrEmptyTypesAreRejectedOnSkillTypes() {
        assertThat(invalidFields(null, null)).containsExactly("skillTypes");
        assertThat(invalidFields(null, Set.of())).containsExactly("skillTypes");
    }

    @Test
    void moreThanThreeTypesAreRejectedOnSkillTypes() {
        assertThat(invalidFields(null, types(SkillType.CONSTRUCTION, SkillType.BEAUTY, SkillType.SECURITY,
                SkillType.EDUCATION))).containsExactly("skillTypes");
    }
}
