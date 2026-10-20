package co.brandon.bolsatrabajo.moderation.dto;
import java.time.Instant;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Size;
public record SuspendAccountRequest(@Future Instant suspendedUntil, @NotBlank @Size(max=1000) String reason) {}
