package co.brandon.bolsatrabajo.moderation.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record ModerationActionRequest(@NotBlank @Size(max=1000) String reason) {}
