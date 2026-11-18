package co.brandon.bolsatrabajo.profiles.dto;

import java.util.Set;

import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SaveJobSeekerProfileRequest(
        @NotBlank @Size(max = 2000) String skills,
        @NotBlank @Size(max = 4000) String experience,
        @NotBlank @Size(max = 1200) String bio,
        boolean available,
        boolean publiclyVisible,
        ExperienceRange experienceRange,
        @NotEmpty @Size(max = 3) @NoneIsExclusive Set<@NotNull SkillType> skillTypes) {}
