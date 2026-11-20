package co.brandon.bolsatrabajo.offers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;

/**
 * El límite diario del contacto de servicios leído de la configuración ({@code app.contact.reveal-daily-limit}),
 * con un valor bajo para poder alcanzarlo. Vive en su propia clase porque cambiar la propiedad crea otro contexto.
 */
@TestPropertySource(properties = "app.contact.reveal-daily-limit=2")
class OfferContactLimitContractTest extends ApiContractIntegrationTest {

    private long activeService(String admin, String authorToken, String title) throws Exception {
        long categoryId = dataOf(json(post("/api/admin/categories"), admin, """
                {"name":"Categoría límite %d"}""".formatted(System.nanoTime() % 1_000_000))).get("id").asLong();
        categoryIds.add(categoryId);
        long id = dataOf(json(post("/api/offers"), authorToken, """
                {"type":"SERVICE","categoryId":%d,"title":"%s","description":"Descripción de la oferta",
                 "responsibilities":"Servicios ofrecidos","municipality":"Puerto Asís","address":null}"""
                .formatted(categoryId, title))).get("id").asLong();
        json(patch("/api/admin/offers/" + id + "/review"), admin, """
                {"approved":true,"reason":"Cumple las reglas"}""");
        return id;
    }

    @Test
    void theThirdDistinctOfferInTheWindowIs429AndARepeatedOneStillDelivers() throws Exception {
        String admin = adminToken();
        String author = tokenOf(verifiedAccount());
        long first = activeService(admin, author, "Servicio uno");
        long second = activeService(admin, author, "Servicio dos");
        long third = activeService(admin, author, "Servicio tres");
        String viewerPhone = verifiedAccount();
        String viewer = tokenOf(viewerPhone);

        expectOk(send(get("/api/offers/" + first + "/contact"), viewer), 200, "/api/offers/" + first + "/contact");
        expectOk(send(get("/api/offers/" + second + "/contact"), viewer), 200, "/api/offers/" + second + "/contact");
        expectError(send(get("/api/offers/" + third + "/contact"), viewer), 429, "CONTACT_REVEAL_LIMIT",
                "/api/offers/" + third + "/contact");
        // Una oferta ya revelada en la ventana se vuelve a entregar sin consumir cupo.
        expectOk(send(get("/api/offers/" + first + "/contact"), viewer), 200, "/api/offers/" + first + "/contact");

        // El rechazo no se registra; las dos primeras y la repetición sí.
        assertThat(jdbc.queryForObject("select count(*) from offer_contact_reveals where viewer_id = "
                + "(select id from user_accounts where phone = ?)", Long.class, viewerPhone)).isEqualTo(3);
    }
}
