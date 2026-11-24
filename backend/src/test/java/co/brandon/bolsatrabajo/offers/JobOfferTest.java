package co.brandon.bolsatrabajo.offers;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.domain.OfferType;

/** El envío a revisión por reportes y la marca de «reportada»: solo desde una oferta activa y se limpia al decidir. */
class JobOfferTest {
    private static final Instant NOW = Instant.parse("2026-11-23T12:00:00Z");
    private static final Instant LATER = NOW.plusSeconds(60);
    private static final String REASON = "La oferta recibió 3 reportes de personas distintas y está en revisión.";

    private static JobOffer offer(OfferStatus status) {
        JobOffer offer = new JobOffer(new UserAccount("Ana Torres", "+573001234567", "hash", NOW),
                new OfferCategory("Comercio", NOW), OfferType.JOB, "Auxiliar", "Descripción", "Atender clientes",
                "Puerto Asís", null, null, null, NOW);
        ReflectionTestUtils.setField(offer, "status", status);
        return offer;
    }

    @Test
    void anActiveOfferGoesToReviewMarkedAsReportedWithTheReason() {
        JobOffer offer = offer(OfferStatus.ACTIVE);

        boolean changed = offer.sendToReview(REASON, LATER);

        assertThat(changed).isTrue();
        assertThat(offer.getStatus()).isEqualTo(OfferStatus.PENDING_REVIEW);
        assertThat(offer.isFlaggedForReview()).isTrue();
        assertThat(offer.getReviewReason()).isEqualTo(REASON);
        assertThat(offer.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    void anOfferThatIsNotActiveDoesNotChange() {
        for (OfferStatus status : new OfferStatus[] {OfferStatus.PENDING_REVIEW, OfferStatus.INACTIVE,
                OfferStatus.REJECTED, OfferStatus.WITHDRAWN, OfferStatus.HIDDEN, OfferStatus.CLOSED}) {
            JobOffer offer = offer(status);

            boolean changed = offer.sendToReview(REASON, LATER);

            assertThat(changed).as(status.name()).isFalse();
            assertThat(offer.getStatus()).as(status.name()).isEqualTo(status);
            assertThat(offer.isFlaggedForReview()).as(status.name()).isFalse();
            assertThat(offer.getReviewReason()).as(status.name()).isNull();
            assertThat(offer.getUpdatedAt()).as(status.name()).isEqualTo(NOW);
        }
    }

    @Test
    void everyModerationDecisionClearsTheReportedMark() {
        for (String action : new String[] {"APPROVE", "REJECT", "HIDE", "CLOSE"}) {
            JobOffer offer = offer(OfferStatus.ACTIVE);
            offer.sendToReview(REASON, NOW);

            offer.moderate(action, "Motivo", LATER);

            assertThat(offer.isFlaggedForReview()).as(action).isFalse();
        }
        JobOffer hidden = offer(OfferStatus.HIDDEN);
        ReflectionTestUtils.setField(hidden, "flaggedForReview", true);
        hidden.moderate("RESTORE", "Motivo", LATER);
        assertThat(hidden.isFlaggedForReview()).isFalse();
    }

    @Test
    void approvingOrRejectingDirectlyAlsoClearsTheMark() {
        JobOffer approved = offer(OfferStatus.ACTIVE);
        approved.sendToReview(REASON, NOW);
        approved.approve(LATER);
        assertThat(approved.isFlaggedForReview()).isFalse();
        assertThat(approved.getStatus()).isEqualTo(OfferStatus.ACTIVE);

        JobOffer rejected = offer(OfferStatus.ACTIVE);
        rejected.sendToReview(REASON, NOW);
        rejected.reject("No cumple las reglas", LATER);
        assertThat(rejected.isFlaggedForReview()).isFalse();
        assertThat(rejected.getStatus()).isEqualTo(OfferStatus.REJECTED);
    }

    @Test
    void theAuthorEditingAnOfferInReviewKeepsItReportedAndPending() {
        JobOffer offer = offer(OfferStatus.ACTIVE);
        offer.sendToReview(REASON, NOW);

        offer.update(new OfferCategory("Comercio", NOW), OfferType.JOB, "Auxiliar de bodega", "Descripción nueva",
                "Atender clientes", "Puerto Asís", null, null, null, null, LATER);

        assertThat(offer.getStatus()).isEqualTo(OfferStatus.PENDING_REVIEW);
        assertThat(offer.isFlaggedForReview()).isTrue();
    }

    @Test
    void aNewOfferIsNotReported() {
        assertThat(offer(OfferStatus.PENDING_REVIEW).isFlaggedForReview()).isFalse();
    }

    // ---- inactivar por la revocación de la verificación de la empresa -----------------------------------------

    @Test
    void anActiveOfferIsInactivatedWithTheReasonAndStopsBeingPublic() {
        JobOffer offer = offer(OfferStatus.ACTIVE);

        boolean changed = offer.inactivate("Se revocó la verificación de la empresa.", LATER);

        assertThat(changed).isTrue();
        assertThat(offer.getStatus()).isEqualTo(OfferStatus.INACTIVE);
        assertThat(offer.getReviewReason()).isEqualTo("Se revocó la verificación de la empresa.");
        assertThat(offer.getUpdatedAt()).isEqualTo(LATER);
    }

    @Test
    void anyOtherStatusIsLeftUntouchedAndReportsNoChange() {
        for (OfferStatus status : OfferStatus.values()) {
            if (status == OfferStatus.ACTIVE) continue;
            JobOffer offer = offer(status);

            boolean changed = offer.inactivate("Motivo", LATER);

            assertThat(changed).withFailMessage("%s no debía cambiar", status).isFalse();
            assertThat(offer.getStatus()).isEqualTo(status);
            assertThat(offer.getReviewReason()).isNull();
            assertThat(offer.getUpdatedAt()).isEqualTo(NOW);
        }
    }

    @Test
    void editingAnInactiveOfferSendsItBackToReview() {
        JobOffer offer = offer(OfferStatus.ACTIVE);
        offer.inactivate("Motivo", NOW);

        offer.update(new OfferCategory("Comercio", NOW), OfferType.JOB, "Auxiliar de bodega", "Descripción nueva",
                "Atender clientes", "Puerto Asís", null, null, null, null, LATER);

        assertThat(offer.getStatus()).isEqualTo(OfferStatus.PENDING_REVIEW);
    }
}
