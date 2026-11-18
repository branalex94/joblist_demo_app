package co.brandon.bolsatrabajo.profiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import tools.jackson.databind.JsonNode;

/**
 * Búsqueda de perfiles contra PostgreSQL real: {@code GET /api/profiles} con el texto ausente, vacío o en blanco
 * no puede fallar (PostgreSQL rechaza {@code lower(bytea)} si recibe un parámetro nulo sin tipo), y respeta el
 * texto, la disponibilidad, la visibilidad, el orden y el contrato de respuesta.
 *
 * <p>Cada prueba usa habilidades con un marcador propio, de modo que no depende de otros perfiles de la base.
 */
class ProfileSearchIntegrationTest extends ApiContractIntegrationTest {
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private String marker;
    private String token;

    @BeforeEach
    void searcher() throws Exception {
        marker = "mk" + SEQUENCE.incrementAndGet() + System.nanoTime() % 100_000;
        token = tokenOf(verifiedAccount());
    }

    // ---- sin texto (el fallo original) --------------------------------------------------------------------

    @Test
    void searchWithoutTextIs200WithAvailableAndVisibleProfilesNewestFirst() throws Exception {
        profile(marker + "-viejo", true, true, "2026-01-01T10:00:00Z");
        profile(marker + "-nuevo", true, true, "2026-03-01T10:00:00Z");
        profile(marker + "-medio", true, true, "2026-02-01T10:00:00Z");

        JsonNode content = dataOf(expectOk(send(get("/api/profiles?size=100"), token), 200, "/api/profiles"))
                .get("content");

        assertThat(mine(content)).containsExactly(marker + "-nuevo", marker + "-medio", marker + "-viejo");
    }

    @Test
    void emptyAndBlankTextBehaveLikeNoText() throws Exception {
        profile(marker, true, true, "2026-01-01T10:00:00Z");

        for (String text : List.of("", "   ")) {
            JsonNode content = dataOf(expectOk(send(get("/api/profiles").param("q", text).param("size", "100"), token),
                    200, "/api/profiles")).get("content");
            assertThat(mine(content)).containsExactly(marker);
        }
    }

    // ---- con texto, sin coincidencias, disponibilidad y visibilidad ---------------------------------------

    @Test
    void textMatchesSkillsOrExperienceIgnoringCase() throws Exception {
        profile(marker + " Soldadura", true, true, "2026-01-01T10:00:00Z");
        profile(marker + "-otro", true, true, "2026-01-02T10:00:00Z");

        JsonNode content = dataOf(expectOk(
                send(get("/api/profiles").param("q", marker.toUpperCase() + " SOLDADURA"), token),
                200, "/api/profiles")).get("content");
        assertThat(mine(content)).containsExactly(marker + " Soldadura");

        // La experiencia también se busca: el perfil de arriba guarda el texto de su habilidad en la experiencia.
        JsonNode byExperience = dataOf(expectOk(send(get("/api/profiles?q=exp-" + marker), token),
                200, "/api/profiles")).get("content");
        assertThat(byExperience.size()).isEqualTo(2);
    }

    @Test
    void noMatchIs200WithAnEmptyPage() throws Exception {
        profile(marker, true, true, "2026-01-01T10:00:00Z");

        expectOk(send(get("/api/profiles?q=zz-no-existe-" + marker), token), 200, "/api/profiles")
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.page.totalElements").value(0));
    }

    @Test
    void unavailableAndHiddenProfilesNeverAppear() throws Exception {
        profile(marker + "-ok", true, true, "2026-01-01T10:00:00Z");
        profile(marker + "-no-disponible", false, true, "2026-01-02T10:00:00Z");
        profile(marker + "-oculto", true, false, "2026-01-03T10:00:00Z");

        JsonNode content = dataOf(expectOk(send(get("/api/profiles?size=100"), token), 200, "/api/profiles"))
                .get("content");
        assertThat(mine(content)).containsExactly(marker + "-ok");

        JsonNode withText = dataOf(expectOk(send(get("/api/profiles?q=" + marker), token), 200, "/api/profiles"))
                .get("content");
        assertThat(mine(withText)).containsExactly(marker + "-ok");
    }

    // ---- contrato de respuesta ----------------------------------------------------------------------------

    @Test
    void successBodyIsTheFullEnvelopeAndExposesNoPrivateData() throws Exception {
        profile(marker, true, true, "2026-01-01T10:00:00Z");

        expectOk(send(get("/api/profiles?q=" + marker), token), 200, "/api/profiles")
                .andExpect(jsonPath("$.details").isEmpty())
                .andExpect(jsonPath("$.data.page.size").isNumber())
                .andExpect(jsonPath("$.data.page.number").value(0))
                .andExpect(jsonPath("$.data.page.totalElements").value(1))
                .andExpect(jsonPath("$.data.page.totalPages").value(1))
                .andExpect(jsonPath("$.data.pageable").doesNotExist())
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.statusCode").doesNotExist())
                .andExpect(jsonPath("$.error").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].fullName").value("Ana T."))
                .andExpect(jsonPath("$.data.content[0].id").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].phone").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].address").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].document").doesNotExist())
                .andExpect(jsonPath("$.data.content[0].accountId").doesNotExist());
    }

    @Test
    void searchWithoutASessionIs401() throws Exception {
        expectError(send(get("/api/profiles"), null), 401, "UNAUTHENTICATED", "/api/profiles");
    }

    @Test
    void unknownSortAndInvalidPaginationAre400() throws Exception {
        expectError(send(get("/api/profiles?sort=zzz"), token), 400, "INVALID_PARAMETER", "/api/profiles")
                .andExpect(jsonPath("$.details[0].field").value("sort"));
        expectError(send(get("/api/profiles?page=-1"), token), 400, "INVALID_PARAMETER", "/api/profiles");
        expectError(send(get("/api/profiles?size=abc"), token), 400, "INVALID_PARAMETER", "/api/profiles");
    }

    // ---- orden solicitado ---------------------------------------------------------------------------------

    @Test
    void requestedAscendingSortIsHonoured() throws Exception {
        profile(marker + "-viejo", true, true, "2026-01-01T10:00:00Z");
        profile(marker + "-nuevo", true, true, "2026-03-01T10:00:00Z");
        profile(marker + "-medio", true, true, "2026-02-01T10:00:00Z");

        JsonNode content = dataOf(expectOk(send(get("/api/profiles?sort=updatedAt,asc&size=100"), token), 200,
                "/api/profiles")).get("content");

        assertThat(mine(content)).containsExactly(marker + "-viejo", marker + "-medio", marker + "-nuevo");
    }

    @Test
    void pagesDoNotRepeatNorSkipProfilesThatShareTheSameUpdateInstant() throws Exception {
        for (int i = 0; i < 5; i++) {
            profile(marker + "-" + i, true, true, "2026-01-01T10:00:00Z");
        }

        List<String> seen = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            JsonNode content = dataOf(expectOk(send(get("/api/profiles?q=" + marker + "&size=2&page=" + page), token),
                    200, "/api/profiles")).get("content");
            seen.addAll(mine(content));
        }

        assertThat(seen).hasSize(5).doesNotHaveDuplicates();
    }

    // ---- ayudas -------------------------------------------------------------------------------------------

    /** Crea una cuenta con su perfil; las habilidades son el texto dado y la experiencia lo repite con un prefijo. */
    private void profile(String skills, boolean available, boolean visible, String updatedAt) throws Exception {
        String phone = newPhone();
        register(phone);
        Long accountId = jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone);
        jdbc.update("insert into job_seeker_profiles (account_id, skills, experience, bio, available, publicly_visible,"
                + " updated_at, version) values (?, ?, ?, 'Responsable', ?, ?, cast(? as timestamptz), 0)",
                accountId, skills, "exp-" + skills, available, visible, updatedAt);
    }

    /** Las habilidades de los perfiles de esta prueba, en el orden en que llegaron. */
    private List<String> mine(JsonNode content) {
        List<String> skills = new ArrayList<>();
        for (JsonNode item : content) {
            String value = item.get("skills").asString();
            if (value.startsWith(marker)) {
                skills.add(value);
            }
        }
        return skills;
    }
}
