package co.brandon.bolsatrabajo.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** El sobre tiene siempre los seis campos del contrato y ninguno de los que viven solo en la cabecera. */
class ApiResponseTest {
    private static final Instant NOW = Instant.parse("2026-11-18T15:04:05.123Z");
    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void serializesExactlyTheSixContractFields() {
        ApiResponse<Map<String, Integer>> response = ApiResponse.ok(Map.of("id", 7)).withContext(NOW, "/api/offers/7");

        JsonNode json = mapper.valueToTree(response);

        assertThat(json.propertyNames())
                .containsExactlyInAnyOrder("data", "code", "msg", "details", "timestamp", "path");
        assertThat(json.get("data").get("id").asInt()).isEqualTo(7);
        assertThat(json.get("code").asString()).isEqualTo("OK");
        assertThat(json.get("msg").asString()).isNotBlank();
        assertThat(json.get("details").isArray()).isTrue();
        assertThat(json.get("details")).isEmpty();
        assertThat(json.get("timestamp").asString()).isEqualTo("2026-11-18T15:04:05.123Z");
        assertThat(json.get("path").asString()).isEqualTo("/api/offers/7");
    }

    @Test
    void nullDataIsSerializedAsNullAndNotOmitted() {
        JsonNode json = mapper.valueToTree(ApiResponse.empty().withContext(NOW, "/api/auth/logout"));

        assertThat(json.has("data")).isTrue();
        assertThat(json.get("data").isNull()).isTrue();
        assertThat(json.get("code").asString()).isEqualTo("OK");
    }

    @Test
    void stateLivesOnlyInTheHeader() {
        JsonNode json = mapper.valueToTree(ApiResponse.ok("x").withContext(NOW, "/p"));

        assertThat(json.has("status")).isFalse();
        assertThat(json.has("statusCode")).isFalse();
        assertThat(json.has("error")).isFalse();
    }

    @Test
    void detailsIsNeverNull() {
        assertThat(new ApiResponse<>(null, "X", "m", null, NOW, "/p").details()).isNotNull().isEmpty();
        assertThat(ApiResponse.ok("x").details()).isEmpty();
    }

    @Test
    void errorResponseCarriesTheCatalogCodeAndFieldDetails() {
        ApiErrorDetail detail = new ApiErrorDetail("title", "NotBlank", "Obligatorio");

        JsonNode json = mapper.valueToTree(
                ApiResponse.error("VALIDATION_FAILED", "Hay datos inválidos.", List.of(detail), NOW, "/api/offers"));

        assertThat(json.get("data").isNull()).isTrue();
        assertThat(json.get("code").asString()).isEqualTo("VALIDATION_FAILED");
        assertThat(json.get("details")).hasSize(1);
        assertThat(json.get("details").get(0).propertyNames()).containsExactlyInAnyOrder("field", "code", "msg");
    }

    @Test
    void createdUsesTheSameSuccessCode() {
        assertThat(ApiResponse.created("x").code()).isEqualTo(ApiResponse.OK);
        assertThat(ApiResponse.created("x").msg()).isNotBlank();
    }
}
