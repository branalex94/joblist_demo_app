package co.brandon.bolsatrabajo.profiles.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveJobSeekerProfileRequest(
        @NotBlank @Size(max = 2000) String skills,
        @NotBlank @Size(max = 4000) String experience,
        @NotBlank @Size(max = 1200) String bio,
        boolean available,
        boolean publiclyVisible) {}
