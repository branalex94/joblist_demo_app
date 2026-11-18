package co.brandon.bolsatrabajo.common.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.error.ApiErrorDetail;

/** El completador añade {@code timestamp} y {@code path} a las respuestas de un controlador y respeta las ya completas. */
class ApiResponseContextAdviceTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-11-18T15:04:05.987654321Z"), ZoneOffset.UTC);
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new Probe())
            .setControllerAdvice(new ApiResponseContextAdvice(clock)).build();

    @Test
    void completesTimestampAndPathOfAControllerResponse() throws Exception {
        mockMvc.perform(get("/probe/resource"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(7))
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.timestamp").value("2026-11-18T15:04:05.987Z"))
                .andExpect(jsonPath("$.path").value("/probe/resource"));
    }

    @Test
    void everyEnvelopeIsJsonUtf8() throws Exception {
        mockMvc.perform(get("/probe/resource"))
                .andExpect(content().contentType("application/json;charset=UTF-8"));
    }

    @Test
    void createdKeepsItsStatusAndGetsTheContext() throws Exception {
        mockMvc.perform(post("/probe/resource"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.path").value("/probe/resource"));
    }

    @Test
    void emptyResponseKeepsNullData() throws Exception {
        mockMvc.perform(post("/probe/action"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value((Object) null))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void doesNotOverwriteAnAlreadyCompleteResponse() throws Exception {
        mockMvc.perform(get("/probe/complete"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.timestamp").value("2026-01-01T00:00:00Z"))
                .andExpect(jsonPath("$.path").value("/otro/path"));
    }

    @RestController
    @RequestMapping("/probe")
    static class Probe {
        @GetMapping("/resource")
        ApiResponse<Map<String, Object>> resource() {
            return ApiResponse.ok(Map.of("id", 7));
        }

        @PostMapping("/resource")
        @ResponseStatus(HttpStatus.CREATED)
        ApiResponse<Map<String, Object>> create() {
            return ApiResponse.created(Map.of("id", 8));
        }

        @PostMapping("/action")
        ApiResponse<Void> action() {
            return ApiResponse.empty();
        }

        @GetMapping("/complete")
        ApiResponse<Void> complete() {
            return ApiResponse.error("X", "m", List.<ApiErrorDetail>of(), Instant.parse("2026-01-01T00:00:00Z"),
                    "/otro/path");
        }
    }
}
