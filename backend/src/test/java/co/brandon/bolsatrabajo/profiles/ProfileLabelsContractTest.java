package co.brandon.bolsatrabajo.profiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;
import tools.jackson.databind.JsonNode;

/** Contrato de {@code PUT} y {@code GET /api/profiles/me} con las etiquetas estructuradas, contra PostgreSQL real. */
class ProfileLabelsContractTest extends ApiContractIntegrationTest {
    private static final String ME = "/api/profiles/me";

    private static String body(String labels) {
        return """
                {"skills":"Soldadura","experience":"Cinco años","bio":"Responsable","available":true,
                 "publiclyVisible":true%s}""".formatted(labels.isEmpty() ? "" : "," + labels);
    }

    private ResultActions save(String token, String labels) throws Exception {
        return json(put(ME), token, body(labels));
    }

    private static List<String> names(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }

    @Test
    void savingReturnsTheFullEnvelopeWithTheLabels() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectOk(save(token, "\"experienceRange\":\"OVER_FIVE\",\"skillTypes\":[\"CONSTRUCTION\",\"TECHNICAL_TRADES\"]"),
                200, ME)
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.statusCode").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist())
                .andExpect(jsonPath("$.data.experienceRange").value("OVER_FIVE"))
                .andExpect(jsonPath("$.data.skillTypes[0]").value("CONSTRUCTION"))
                .andExpect(jsonPath("$.data.skillTypes[1]").value("TECHNICAL_TRADES"));
    }

    @Test
    void readingReturnsTheSameLabelsAsSaving() throws Exception {
        String token = tokenOf(verifiedAccount());
        JsonNode saved = dataOf(save(token,
                "\"experienceRange\":\"ONE_TO_THREE\",\"skillTypes\":[\"BEAUTY\",\"SECURITY\"]"));

        JsonNode read = dataOf(expectOk(send(get(ME), token), 200, ME));

        assertThat(read.get("experienceRange")).isEqualTo(saved.get("experienceRange"));
        assertThat(names(read.get("skillTypes"))).containsExactlyInAnyOrder("BEAUTY", "SECURITY");
        assertThat(read.propertyNames()).containsExactlyElementsOf(saved.propertyNames());
    }

    @Test
    void savingAgainReplacesTheLabels() throws Exception {
        String token = tokenOf(verifiedAccount());
        save(token, "\"experienceRange\":\"UNDER_1\",\"skillTypes\":[\"CONSTRUCTION\",\"SECURITY\"]");

        save(token, "\"skillTypes\":[\"BEAUTY\"]");

        JsonNode read = dataOf(send(get(ME), token));
        assertThat(names(read.get("skillTypes"))).containsExactly("BEAUTY");
        assertThat(read.get("experienceRange").isNull()).isTrue();
    }

    @Test
    void repeatedTypesCollapse() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectOk(save(token, "\"skillTypes\":[\"BEAUTY\",\"BEAUTY\"]"), 200, ME)
                .andExpect(jsonPath("$.data.skillTypes.length()").value(1))
                .andExpect(jsonPath("$.data.skillTypes[0]").value("BEAUTY"));
    }

    @Test
    void noSkillsHighlightedIsAcceptedOnItsOwn() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectOk(save(token, "\"skillTypes\":[\"NONE\"]"), 200, ME)
                .andExpect(jsonPath("$.data.skillTypes[0]").value("NONE"))
                .andExpect(jsonPath("$.data.skillTypes.length()").value(1));
    }

    @Test
    void theExperienceRangeIsOptionalAbsentOrNull() throws Exception {
        String token = tokenOf(verifiedAccount());

        expectOk(save(token, "\"skillTypes\":[\"CONSTRUCTION\"]"), 200, ME)
                .andExpect(jsonPath("$.data.experienceRange").value((Object) null));
        expectOk(save(token, "\"experienceRange\":null,\"skillTypes\":[\"CONSTRUCTION\"]"), 200, ME)
                .andExpect(jsonPath("$.data.experienceRange").value((Object) null));
    }

    @Test
    void everyListedValueIsAcceptedAndReturned() throws Exception {
        String token = tokenOf(verifiedAccount());

        for (ExperienceRange range : ExperienceRange.values()) {
            expectOk(save(token, "\"experienceRange\":\"%s\",\"skillTypes\":[\"OTHER\"]".formatted(range)), 200, ME)
                    .andExpect(jsonPath("$.data.experienceRange").value(range.name()));
        }
        for (SkillType type : SkillType.values()) {
            expectOk(save(token, "\"skillTypes\":[\"%s\"]".formatted(type)), 200, ME)
                    .andExpect(jsonPath("$.data.skillTypes[0]").value(type.name()));
            assertThat(names(dataOf(send(get(ME), token)).get("skillTypes"))).containsExactly(type.name());
        }
    }

    @Test
    void aLegacyProfileWithoutLabelsReadsAsNullAndEmpty() throws Exception {
        String phone = verifiedAccount();
        jdbc.update("insert into job_seeker_profiles (account_id, skills, experience, bio, available, publicly_visible,"
                + " updated_at, version) select id, 'Ventas', 'Dos años', 'Puntual', true, true, now(), 0"
                + " from user_accounts where phone = ?", phone);

        expectOk(send(get(ME), tokenOf(phone)), 200, ME)
                .andExpect(jsonPath("$.data.experienceRange").value((Object) null))
                .andExpect(jsonPath("$.data.skillTypes").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "\"experienceRange\":\"MUCHOS\",\"skillTypes\":[\"BEAUTY\"]",
            "\"skillTypes\":[\"NINGUNO\"]"})
    void anUnknownValueIsMalformedRequestAndTheProfileDoesNotChange(String labels) throws Exception {
        String token = tokenOf(verifiedAccount());
        save(token, "\"skillTypes\":[\"CONSTRUCTION\"]");

        expectError(save(token, labels), 400, "MALFORMED_REQUEST", ME);

        assertThat(names(dataOf(send(get(ME), token)).get("skillTypes"))).containsExactly("CONSTRUCTION");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "\"skillTypes\":null",
            "\"skillTypes\":[]",
            "\"skillTypes\":[\"CONSTRUCTION\",\"BEAUTY\",\"SECURITY\",\"EDUCATION\"]",
            "\"skillTypes\":[\"NONE\",\"BEAUTY\"]"})
    void invalidSkillTypesAreValidationFailedOnSkillTypesAndTheProfileDoesNotChange(String labels) throws Exception {
        String token = tokenOf(verifiedAccount());
        save(token, "\"skillTypes\":[\"CONSTRUCTION\"]");

        expectError(save(token, labels), 400, "VALIDATION_FAILED", ME)
                .andExpect(jsonPath("$.details[0].field").value("skillTypes"))
                .andExpect(jsonPath("$.details[0].code").isNotEmpty())
                .andExpect(jsonPath("$.details[0].msg").isNotEmpty());

        assertThat(names(dataOf(send(get(ME), token)).get("skillTypes"))).containsExactly("CONSTRUCTION");
    }

    @Test
    void withoutASessionBothEndpointsAre401() throws Exception {
        expectError(send(get(ME), null), 401, "UNAUTHENTICATED", ME);
        expectError(save(null, "\"skillTypes\":[\"BEAUTY\"]"), 401, "UNAUTHENTICATED", ME);
    }
}
