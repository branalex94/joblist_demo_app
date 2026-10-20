package co.brandon.bolsatrabajo.profiles.dto;

import java.time.Instant;

public record JobSeekerProfileResponse(String fullName, String skills, String experience, String bio,
        boolean available, boolean publiclyVisible, Instant updatedAt) {}
