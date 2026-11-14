package co.brandon.bolsatrabajo.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ApiErrorFactoryTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-14T10:15:30.123456789Z"), ZoneOffset.UTC);
    private final ApiErrorFactory factory = new ApiErrorFactory(clock);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/offers/9");

    @Test
    void detailsIsNeverNull() {
        ApiErrorResponse body = factory.create(request, ErrorCode.RESOURCE_NOT_FOUND);

        assertThat(body.details()).isNotNull().isEmpty();
        assertThat(new ApiErrorResponse(Instant.now(), 400, "Bad Request", "X", "m", "/p", null).details()).isEmpty();
    }

    @Test
    void buildsTheSingleBodyFromTheCatalog() {
        ApiErrorResponse body = factory.create(request, ErrorCode.RESOURCE_NOT_FOUND);

        assertThat(body.status()).isEqualTo(404);
        assertThat(body.error()).isEqualTo("Not Found");
        assertThat(body.code()).isEqualTo("RESOURCE_NOT_FOUND");
        assertThat(body.message()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND.defaultMessage());
        assertThat(body.path()).isEqualTo("/api/offers/9");
    }

    @Test
    void timestampIsUtcWithMillisecondPrecision() {
        ApiErrorResponse body = factory.create(request, ErrorCode.INTERNAL_ERROR);

        assertThat(body.timestamp()).isEqualTo(Instant.parse("2026-11-14T10:15:30.123Z"));
    }

    @Test
    void apiExceptionKeepsItsMessageAndDetails() {
        ApiErrorDetail detail = new ApiErrorDetail("phone", "NOT_BLANK", "Obligatorio");
        ApiException exception = new ApiException(ErrorCode.VALIDATION_FAILED, "Mensaje propio", List.of(detail));

        ApiErrorResponse body = factory.create(request, exception);

        assertThat(body.code()).isEqualTo("VALIDATION_FAILED");
        assertThat(body.message()).isEqualTo("Mensaje propio");
        assertThat(body.details()).containsExactly(detail);
    }
}
