package co.brandon.bolsatrabajo.profiles.dto;

import java.time.Instant;
import java.util.List;

import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;

public record JobSeekerProfileResponse(String fullName, String skills, String experience, String bio,
        boolean available, boolean publiclyVisible, ExperienceRange experienceRange, List<SkillType> skillTypes,
        Instant updatedAt) {}
