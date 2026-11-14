package co.brandon.bolsatrabajo.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import jakarta.servlet.RequestDispatcher;

class ApiErrorControllerTest {
    private final ApiErrorController controller = new ApiErrorController(new ApiErrorFactory(Clock.systemUTC()));

    private MockHttpServletRequest errorDispatch(int status, String originalPath) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/error");
        request.setAttribute(RequestDispatcher.ERROR_STATUS_CODE, status);
        request.setAttribute(RequestDispatcher.ERROR_REQUEST_URI, originalPath);
        return request;
    }

    @Test
    void containerErrorsUseTheSingleBodyAndTheOriginalPath() {
        var response = controller.error(errorDispatch(404, "/missing"));

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo("application/json;charset=UTF-8");
        assertThat(response.getBody().code()).isEqualTo("RESOURCE_NOT_FOUND");
        assertThat(response.getBody().path()).isEqualTo("/missing");
        assertThat(response.getBody().details()).isEmpty();
    }

    @Test
    void unknownStatusFallsBackToInternalError() {
        var response = controller.error(new MockHttpServletRequest("GET", "/error"));

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody().code()).isEqualTo("INTERNAL_ERROR");
    }
}
