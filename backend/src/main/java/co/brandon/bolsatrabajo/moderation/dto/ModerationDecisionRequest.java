package co.brandon.bolsatrabajo.moderation.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
public record ModerationDecisionRequest(@NotBlank String decision, @NotBlank @Size(max=1000) String reason) {}
