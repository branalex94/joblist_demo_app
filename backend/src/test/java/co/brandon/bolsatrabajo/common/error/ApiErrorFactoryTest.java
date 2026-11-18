package co.brandon.bolsatrabajo.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class ApiErrorFactoryTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-14T10:15:30.123456789Z"), ZoneOffset.UTC);
    private final ApiErrorFactory factory = new ApiErrorFactory(clock);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/offers/9");

    @Test
    void detailsIsNeverNull() {
        ApiResponse<Void> body = factory.create(request, ErrorCode.RESOURCE_NOT_FOUND).body();

        assertThat(body.details()).isNotNull().isEmpty();
        assertThat(new ApiResponse<>(null, "X", "m", null, Instant.now(), "/p").details()).isEmpty();
    }

    @Test
    void buildsTheEnvelopeFromTheCatalogAndKeepsTheStatusApart() {
        ErrorOutcome outcome = factory.create(request, ErrorCode.RESOURCE_NOT_FOUND);

        assertThat(outcome.status()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(outcome.body().data()).isNull();
        assertThat(outcome.body().code()).isEqualTo("RESOURCE_NOT_FOUND");
        assertThat(outcome.body().msg()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND.defaultMessage());
        assertThat(outcome.body().path()).isEqualTo("/api/offers/9");
    }

    @Test
    void theSerializedBodyHasNoStatusOrErrorFields() {
        JsonNode json = JsonMapper.builder().build().valueToTree(factory.create(request, ErrorCode.INTERNAL_ERROR).body());

        assertThat(json.propertyNames()).containsExactlyInAnyOrder("data", "code", "msg", "details", "timestamp", "path");
        assertThat(json.has("status")).isFalse();
        assertThat(json.has("error")).isFalse();
    }

    @Test
    void timestampIsUtcWithMillisecondPrecision() {
        ApiResponse<Void> body = factory.create(request, ErrorCode.INTERNAL_ERROR).body();

        assertThat(body.timestamp()).isEqualTo(Instant.parse("2026-11-14T10:15:30.123Z"));
    }

    @Test
    void apiExceptionKeepsItsMessageAndDetails() {
        ApiErrorDetail detail = new ApiErrorDetail("phone", "NOT_BLANK", "Obligatorio");
        ApiException exception = new ApiException(ErrorCode.VALIDATION_FAILED, "Mensaje propio", List.of(detail));

        ErrorOutcome outcome = factory.create(request, exception);

        assertThat(outcome.status()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(outcome.body().code()).isEqualTo("VALIDATION_FAILED");
        assertThat(outcome.body().msg()).isEqualTo("Mensaje propio");
        assertThat(outcome.body().details()).containsExactly(detail);
    }

    @Test
    void detailSerializesFieldCodeAndMsg() {
        JsonNode json = JsonMapper.builder().build().valueToTree(new ApiErrorDetail("phone", "NOT_BLANK", "Obligatorio"));

        assertThat(json.propertyNames()).containsExactlyInAnyOrder("field", "code", "msg");
    }
}
