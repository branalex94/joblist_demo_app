package co.brandon.bolsatrabajo.profiles.dto;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.Set;

import co.brandon.bolsatrabajo.profiles.domain.SkillType;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;

/** {@link SkillType#NONE} («Sin habilidades destacadas») no se combina con ningún otro tipo. */
@Documented
@Constraint(validatedBy = NoneIsExclusive.Validator.class)
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER})
@Retention(RetentionPolicy.RUNTIME)
public @interface NoneIsExclusive {
    String message() default "«Sin habilidades destacadas» no se combina con otro tipo de habilidad.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    class Validator implements ConstraintValidator<NoneIsExclusive, Set<SkillType>> {
        @Override
        public boolean isValid(Set<SkillType> value, ConstraintValidatorContext context) {
            return value == null || !value.contains(SkillType.NONE) || value.size() == 1;
        }
    }
}
