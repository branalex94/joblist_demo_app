package co.brandon.bolsatrabajo.offers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import tools.jackson.databind.JsonNode;

/**
 * Búsqueda pública de ofertas contra PostgreSQL real: {@code GET /api/offers} con cada filtro opcional ({@code q},
 * {@code categoryId}, {@code type}, {@code municipality}) ausente, vacío o presente, solo y combinado, nunca falla
 * y solo devuelve ofertas activas. Los parámetros nulos sin tipo que PostgreSQL rechaza no pueden llegar a las
 * funciones de texto de la consulta.
 *
 * <p>Cada prueba usa títulos con un marcador propio, de modo que no depende de otras ofertas de la base.
 */
class OfferSearchIntegrationTest extends ApiContractIntegrationTest {
    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private String marker;
    private String admin;
    private String author;
    private long carpentry;
    private long cooking;

    @BeforeEach
    void catalogue() throws Exception {
        marker = "mk" + SEQUENCE.incrementAndGet() + System.nanoTime() % 100_000;
        admin = adminToken();
        author = tokenOf(verifiedAccount());
        carpentry = newCategory("Carpintería");
        cooking = newCategory("Cocina");
    }

    // ---- filtros ausentes o vacíos ------------------------------------------------------------------------

    @Test
    void searchWithoutFiltersIs200AndListsOnlyActiveOffers() throws Exception {
        publish("-a", carpentry, "JOB", "Puerto Asís", true);
        publish("-pendiente", carpentry, "JOB", "Puerto Asís", false);

        assertThat(titles(search())).containsExactly(marker + "-a");
    }

    @Test
    void emptyAndBlankFiltersBehaveLikeNoFilters() throws Exception {
        publish("-a", carpentry, "JOB", "Puerto Asís", true);
        publish("-b", cooking, "SERVICE", "Mocoa", true);

        for (String empty : List.of("", "   ")) {
            JsonNode content = search(get("/api/offers").param("q", empty).param("municipality", empty)
                    .param("categoryId", "").param("type", ""));
            assertThat(titles(content)).containsExactlyInAnyOrder(marker + "-a", marker + "-b");
        }
    }

    // ---- cada filtro solo ---------------------------------------------------------------------------------

    @Test
    void textFilterMatchesTitleIgnoringCase() throws Exception {
        publish("-soldador", carpentry, "JOB", "Puerto Asís", true);
        publish("-cocinero", cooking, "JOB", "Puerto Asís", true);

        assertThat(titles(search("q", marker.toUpperCase() + "-SOLDADOR"))).containsExactly(marker + "-soldador");
        assertThat(titles(search("q", "zz-no-existe-" + marker))).isEmpty();
    }

    @Test
    void categoryFilterKeepsOnlyThatCategory() throws Exception {
        publish("-a", carpentry, "JOB", "Puerto Asís", true);
        publish("-b", cooking, "JOB", "Puerto Asís", true);

        assertThat(titles(search("categoryId", String.valueOf(cooking)))).containsExactly(marker + "-b");
    }

    @Test
    void typeFilterKeepsOnlyThatType() throws Exception {
        publish("-empleo", carpentry, "JOB", "Puerto Asís", true);
        publish("-servicio", carpentry, "SERVICE", "Puerto Asís", true);

        assertThat(titles(search("type", "SERVICE"))).containsExactly(marker + "-servicio");
        assertThat(titles(search("type", "JOB"))).containsExactly(marker + "-empleo");
    }

    @Test
    void municipalityFilterMatchesPartOfTheNameIgnoringCase() throws Exception {
        publish("-a", carpentry, "JOB", "Puerto Asís", true);
        publish("-b", carpentry, "JOB", "Mocoa", true);

        assertThat(titles(search("municipality", "PUERTO"))).containsExactly(marker + "-a");
        assertThat(titles(search("municipality", "mocoa"))).containsExactly(marker + "-b");
    }

    // ---- combinados ---------------------------------------------------------------------------------------

    @Test
    void combinedFiltersNarrowTheResult() throws Exception {
        publish("-uno", carpentry, "JOB", "Puerto Asís", true);
        publish("-dos", carpentry, "SERVICE", "Puerto Asís", true);
        publish("-tres", cooking, "JOB", "Puerto Asís", true);
        publish("-cuatro", carpentry, "JOB", "Mocoa", true);

        JsonNode content = search(get("/api/offers").param("q", marker).param("categoryId", String.valueOf(carpentry))
                .param("type", "JOB").param("municipality", "puerto"));

        assertThat(titles(content)).containsExactly(marker + "-uno");
    }

    @Test
    void textAndSomeFiltersWithTheRestAbsent() throws Exception {
        publish("-a", carpentry, "JOB", "Puerto Asís", true);
        publish("-b", cooking, "JOB", "Puerto Asís", true);

        assertThat(titles(search(get("/api/offers").param("q", marker).param("type", "JOB")))).hasSize(2);
        assertThat(titles(search(get("/api/offers").param("categoryId", String.valueOf(carpentry))
                .param("municipality", "asís")))).containsExactly(marker + "-a");
    }

    // ---- contrato de respuesta ----------------------------------------------------------------------------

    @Test
    void successBodyIsTheEnvelopeWithAPageAndNoCountOnAnEmptyResult() throws Exception {
        publish("-a", carpentry, "JOB", "Puerto Asís", true);

        expectOk(send(get("/api/offers").param("q", marker), null), 200, "/api/offers")
                .andExpect(jsonPath("$.data.page.totalElements").value(1))
                .andExpect(jsonPath("$.data.pageable").doesNotExist());
        expectOk(send(get("/api/offers").param("q", "zz-no-existe-" + marker), null), 200, "/api/offers")
                .andExpect(jsonPath("$.data.content").isEmpty())
                .andExpect(jsonPath("$.data.page.totalElements").value(0));
    }

    // ---- ayudas -------------------------------------------------------------------------------------------

    private long newCategory(String name) throws Exception {
        long id = dataOf(json(post("/api/admin/categories"), admin, """
                {"name":"%s %s"}""".formatted(name, marker))).get("id").asLong();
        categoryIds.add(id);
        return id;
    }

    /** Publica una oferta con título {@code marker + suffix}; si {@code approved}, la deja activa. */
    private void publish(String suffix, long categoryId, String type, String municipality, boolean approved)
            throws Exception {
        long id = dataOf(json(post("/api/offers"), author, """
                {"type":"%s","categoryId":%d,"title":"%s","description":"Descripción de la oferta",
                 "responsibilities":"Responsabilidades del cargo","municipality":"%s",
                 "salaryMin":1500000,"salaryMax":2000000,"address":null}"""
                .formatted(type, categoryId, marker + suffix, municipality))).get("id").asLong();
        if (approved) {
            json(patch("/api/admin/offers/" + id + "/review"), admin, """
                    {"approved":true,"reason":"Cumple las reglas"}""");
        }
    }

    private JsonNode search(String name, String value) throws Exception {
        return search(get("/api/offers").param(name, value));
    }

    /** Sin filtros, limitado a las ofertas de la prueba por su marcador cuando la base trae otras. */
    private JsonNode search() throws Exception {
        return search(get("/api/offers"));
    }

    private JsonNode search(MockHttpServletRequestBuilder request) throws Exception {
        return dataOf(expectOk(send(request.param("size", "100"), null), 200, "/api/offers")).get("content");
    }

    /** Los títulos de las ofertas de esta prueba, en el orden en que llegaron. */
    private List<String> titles(JsonNode content) {
        List<String> titles = new ArrayList<>();
        for (JsonNode item : content) {
            String title = item.get("title").asString();
            if (title.startsWith(marker)) {
                titles.add(title);
            }
        }
        return titles;
    }
}
