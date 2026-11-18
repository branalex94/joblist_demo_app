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

    // ---- filtros por etiqueta -----------------------------------------------------------------------------

    private List<String> search(String query) throws Exception {
        String separator = query.isEmpty() ? "" : "&";
        return mine(dataOf(expectOk(send(get("/api/profiles?size=100" + separator + query), token), 200,
                "/api/profiles")).get("content"));
    }

    private void labelled(String name, String range, String... types) throws Exception {
        profile(marker + name, true, true, "2026-01-01T10:00:00Z", range, types);
    }

    @Test
    void absentEmptyAndPresentFiltersAllWork() throws Exception {
        labelled("-a", "OVER_FIVE", "CONSTRUCTION");
        labelled("-b", "UNDER_1", "BEAUTY");
        labelled("-sin", null);

        assertThat(search("")).containsExactlyInAnyOrder(marker + "-a", marker + "-b", marker + "-sin");
        assertThat(search("skillTypes=&experienceRanges=")).containsExactlyInAnyOrder(marker + "-a", marker + "-b",
                marker + "-sin");
        assertThat(search("experienceRanges=OVER_FIVE")).containsExactly(marker + "-a");
        assertThat(search("skillTypes=BEAUTY")).containsExactly(marker + "-b");
    }

    @Test
    void severalRangesCombineWithOrAsCommaOrRepeatedParameter() throws Exception {
        labelled("-a", "THREE_TO_FIVE", "BEAUTY");
        labelled("-b", "OVER_FIVE", "BEAUTY");
        labelled("-c", "UNDER_1", "BEAUTY");

        assertThat(search("experienceRanges=THREE_TO_FIVE,OVER_FIVE"))
                .containsExactlyInAnyOrder(marker + "-a", marker + "-b");
        assertThat(search("experienceRanges=THREE_TO_FIVE&experienceRanges=OVER_FIVE"))
                .containsExactlyInAnyOrder(marker + "-a", marker + "-b");
    }

    @Test
    void severalTypesDoNotRepeatProfilesNorInflateTheTotal() throws Exception {
        labelled("-ambos", null, "FOOD_KITCHEN", "BEAUTY");
        labelled("-uno", null, "BEAUTY");
        labelled("-otro", null, "SECURITY");

        assertThat(search("skillTypes=FOOD_KITCHEN,BEAUTY")).containsExactlyInAnyOrder(marker + "-ambos", marker + "-uno");
        expectOk(send(get("/api/profiles?q=" + marker + "&skillTypes=FOOD_KITCHEN,BEAUTY"), token), 200,
                "/api/profiles").andExpect(jsonPath("$.data.page.totalElements").value(2));
    }

    @Test
    void filtersCombineWithAndBetweenThemselvesAndWithTheText() throws Exception {
        labelled("-soldadura-a", "OVER_FIVE", "CONSTRUCTION");
        labelled("-soldadura-b", "UNDER_1", "CONSTRUCTION");
        labelled("-soldadura-c", "OVER_FIVE", "BEAUTY");
        labelled("-otro", "OVER_FIVE", "CONSTRUCTION");

        assertThat(search("q=" + marker + "-soldadura&skillTypes=CONSTRUCTION&experienceRanges=OVER_FIVE"))
                .containsExactly(marker + "-soldadura-a");
    }

    @Test
    void profilesWithoutLabelsAreExcludedByAFilterAndIncludedWithoutOne() throws Exception {
        labelled("-con", "OVER_FIVE", "CONSTRUCTION");
        labelled("-sin", null);

        assertThat(search("skillTypes=CONSTRUCTION")).containsExactly(marker + "-con");
        assertThat(search("experienceRanges=OVER_FIVE")).containsExactly(marker + "-con");
        assertThat(search("")).containsExactlyInAnyOrder(marker + "-con", marker + "-sin");
    }

    @Test
    void aFilterWithoutMatchesIs200WithAnEmptyPage() throws Exception {
        labelled("-a", "OVER_FIVE", "CONSTRUCTION");

        expectOk(send(get("/api/profiles?q=" + marker + "&skillTypes=EDUCATION"), token), 200, "/api/profiles")
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.page.totalElements").value(0));
    }

    @Test
    void filteredPagesWithAscendingSortDoNotRepeatNorSkipProfiles() throws Exception {
        for (int i = 0; i < 5; i++) {
            profile(marker + "-" + i, true, true, "2026-01-0" + (i % 2 + 1) + "T10:00:00Z", "OVER_FIVE",
                    i % 2 == 0 ? new String[] {"CONSTRUCTION", "BEAUTY"} : new String[] {"CONSTRUCTION"});
        }
        profile(marker + "-fuera", true, true, "2026-01-01T10:00:00Z", "OVER_FIVE", "SECURITY");

        List<String> seen = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            JsonNode content = dataOf(expectOk(send(get("/api/profiles?q=" + marker
                    + "&skillTypes=CONSTRUCTION,BEAUTY&sort=updatedAt,asc&size=2&page=" + page), token), 200,
                    "/api/profiles")).get("content");
            seen.addAll(mine(content));
        }

        assertThat(seen).hasSize(5).doesNotHaveDuplicates().doesNotContain(marker + "-fuera");
    }

    @Test
    void unavailableAndHiddenProfilesStayHiddenWithFilters() throws Exception {
        profile(marker + "-ok", true, true, "2026-01-01T10:00:00Z", "OVER_FIVE", "BEAUTY");
        profile(marker + "-no-disponible", false, true, "2026-01-02T10:00:00Z", "OVER_FIVE", "BEAUTY");
        profile(marker + "-oculto", true, false, "2026-01-03T10:00:00Z", "OVER_FIVE", "BEAUTY");

        assertThat(search("skillTypes=BEAUTY&experienceRanges=OVER_FIVE")).containsExactly(marker + "-ok");
    }

    @Test
    void publicProfilesExposeTheirLabels() throws Exception {
        labelled("-a", "ONE_TO_THREE", "BEAUTY", "SECURITY");
        labelled("-sin", null);

        JsonNode content = dataOf(expectOk(send(get("/api/profiles?size=100&q=" + marker), token), 200,
                "/api/profiles")).get("content");
        for (JsonNode item : content) {
            if (item.get("skills").asString().equals(marker + "-a")) {
                assertThat(item.get("experienceRange").asString()).isEqualTo("ONE_TO_THREE");
                assertThat(item.get("skillTypes").valueStream().map(JsonNode::asString).toList())
                        .containsExactlyInAnyOrder("BEAUTY", "SECURITY");
            } else {
                assertThat(item.get("experienceRange").isNull()).isTrue();
                assertThat(item.get("skillTypes")).isEmpty();
            }
        }
    }

    @Test
    void anUnknownFilterValueIs400OnThatParameterAndWithoutASessionIs401() throws Exception {
        expectError(send(get("/api/profiles?skillTypes=NINGUNO"), token), 400, "INVALID_PARAMETER", "/api/profiles")
                .andExpect(jsonPath("$.details[0].field").value("skillTypes"));
        expectError(send(get("/api/profiles?experienceRanges=MUCHOS"), token), 400, "INVALID_PARAMETER",
                "/api/profiles").andExpect(jsonPath("$.details[0].field").value("experienceRanges"));
        expectError(send(get("/api/profiles?skillTypes=BEAUTY"), null), 401, "UNAUTHENTICATED", "/api/profiles");
    }

    // ---- ayudas -------------------------------------------------------------------------------------------

    /** Crea una cuenta con su perfil; las habilidades son el texto dado y la experiencia lo repite con un prefijo. */
    private void profile(String skills, boolean available, boolean visible, String updatedAt) throws Exception {
        profile(skills, available, visible, updatedAt, null);
    }

    /** Igual que arriba, con etiquetas: {@code range} puede ser {@code null} y {@code types} puede ir vacío. */
    private void profile(String skills, boolean available, boolean visible, String updatedAt, String range,
            String... types) throws Exception {
        String phone = newPhone();
        register(phone);
        Long accountId = jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone);
        jdbc.update("insert into job_seeker_profiles (account_id, skills, experience, bio, available, publicly_visible,"
                + " updated_at, version, experience_range) values (?, ?, ?, 'Responsable', ?, ?,"
                + " cast(? as timestamptz), 0, ?)",
                accountId, skills, "exp-" + skills, available, visible, updatedAt, range);
        Long profileId = jdbc.queryForObject("select id from job_seeker_profiles where account_id = ?", Long.class,
                accountId);
        for (String type : types) {
            jdbc.update("insert into job_seeker_profile_skill_types (profile_id, skill_type) values (?, ?)", profileId,
                    type);
        }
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
