package co.brandon.bolsatrabajo.profiles.dto;

import java.time.Instant;

public record PublicJobSeekerProfileResponse(String fullName, String skills, String experience,
        String bio, Instant updatedAt) {}
