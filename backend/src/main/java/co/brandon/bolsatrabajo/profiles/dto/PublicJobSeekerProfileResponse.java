package co.brandon.bolsatrabajo.profiles.dto;

import java.time.Instant;
import java.util.List;

import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;

public record PublicJobSeekerProfileResponse(String fullName, String skills, String experience,
        String bio, ExperienceRange experienceRange, List<SkillType> skillTypes, Instant updatedAt) {}
