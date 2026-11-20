package co.brandon.bolsatrabajo.offers;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import co.brandon.bolsatrabajo.offers.persistence.OfferContactRevealRepository;

/**
 * Las dos consultas del límite de contactos contra PostgreSQL real: ofertas distintas reveladas en una ventana y
 * existencia de una revelación de esa cuenta y oferta. Los parámetros llevan siempre valor (ids e instante).
 */
class OfferContactRevealRepositoryIntegrationTest extends ApiContractIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-11-20T12:00:00Z");
    private static final Instant WINDOW_START = NOW.minus(Duration.ofHours(24));

    @Autowired private OfferContactRevealRepository reveals;

    @Test
    void withoutRowsTheCountIsZeroAndNothingIsRevealed() throws Exception {
        long viewer = accountId(verifiedAccount());
        long offer = serviceOffer(accountId(verifiedAccount()));

        assertThat(reveals.countDistinctOffersRevealedSince(viewer, WINDOW_START)).isZero();
        assertThat(reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(viewer, offer, WINDOW_START)).isFalse();
    }

    @Test
    void aRepeatedOfferCountsOnce() throws Exception {
        long viewer = accountId(verifiedAccount());
        long offer = serviceOffer(accountId(verifiedAccount()));
        reveal(viewer, offer, NOW.minus(Duration.ofHours(3)));
        reveal(viewer, offer, NOW.minus(Duration.ofHours(1)));

        assertThat(reveals.countDistinctOffersRevealedSince(viewer, WINDOW_START)).isEqualTo(1);
        assertThat(reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(viewer, offer, WINDOW_START)).isTrue();
    }

    @Test
    void distinctOffersAreAllCounted() throws Exception {
        long viewer = accountId(verifiedAccount());
        long author = accountId(verifiedAccount());
        reveal(viewer, serviceOffer(author), NOW.minus(Duration.ofHours(2)));
        reveal(viewer, serviceOffer(author), NOW.minus(Duration.ofHours(1)));
        reveal(viewer, serviceOffer(author), NOW.minus(Duration.ofMinutes(5)));

        assertThat(reveals.countDistinctOffersRevealedSince(viewer, WINDOW_START)).isEqualTo(3);
    }

    @Test
    void rowsOutsideTheWindowAreIgnored() throws Exception {
        long viewer = accountId(verifiedAccount());
        long offer = serviceOffer(accountId(verifiedAccount()));
        reveal(viewer, offer, WINDOW_START.minusSeconds(1));
        reveal(viewer, serviceOffer(accountId(verifiedAccount())), WINDOW_START);

        assertThat(reveals.countDistinctOffersRevealedSince(viewer, WINDOW_START)).isZero();
        assertThat(reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(viewer, offer, WINDOW_START)).isFalse();
    }

    @Test
    void rowsOfAnotherAccountDoNotCount() throws Exception {
        long viewer = accountId(verifiedAccount());
        long other = accountId(verifiedAccount());
        long offer = serviceOffer(accountId(verifiedAccount()));
        reveal(other, offer, NOW.minus(Duration.ofHours(1)));

        assertThat(reveals.countDistinctOffersRevealedSince(viewer, WINDOW_START)).isZero();
        assertThat(reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(viewer, offer, WINDOW_START)).isFalse();
        assertThat(reveals.countDistinctOffersRevealedSince(other, WINDOW_START)).isEqualTo(1);
    }

    // ---- datos --------------------------------------------------------------------------------------------

    private long accountId(String phone) {
        return jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone);
    }

    /** Inserta una oferta de servicio activa del autor, con una categoría propia que la limpieza elimina. */
    private long serviceOffer(long authorId) {
        long categoryId = jdbc.queryForObject(
                "insert into offer_categories (active, created_at, name) values (true, now(), ?) returning id",
                Long.class, "Categoría contacto " + System.nanoTime());
        categoryIds.add(categoryId);
        return jdbc.queryForObject("""
                insert into job_offers (flagged_for_review, author_id, category_id, created_at, updated_at, version, type,
                    status, title, description, responsibilities, municipality)
                values (false, ?, ?, now(), now(), 0, 'SERVICE', 'ACTIVE', 'Plomería', 'Descripción', 'Servicios',
                    'Puerto Asís')
                returning id""", Long.class, authorId, categoryId);
    }

    private void reveal(long viewerId, long offerId, Instant at) {
        jdbc.update("insert into offer_contact_reveals (offer_id, viewer_id, revealed_at) values (?, ?, ?)",
                offerId, viewerId, java.sql.Timestamp.from(at));
    }
}
