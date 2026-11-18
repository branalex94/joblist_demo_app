package co.brandon.bolsatrabajo.publicapi;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;

@RestController
@RequestMapping("/api/public/health")
public class PublicHealthController {
    @GetMapping
    public ApiResponse<HealthResponse> health() {
        return ApiResponse.ok(new HealthResponse("ok"), "El servicio está disponible.");
    }

    public record HealthResponse(String status) {}
}
