package co.brandon.bolsatrabajo.offers;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.support.TransactionTemplate;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

/**
 * La consulta del listado administrativo contra PostgreSQL real: solo devuelve las ofertas del estado pedido, respeta
 * el orden y la paginación, y entrega el autor y la categoría ya cargados. El estado siempre lleva valor.
 *
 * <p>La base se comparte con otras pruebas, así que las comprobaciones se limitan a las ofertas creadas aquí.
 */
class JobOfferRepositoryIntegrationTest extends ApiContractIntegrationTest {
    private static final Instant NOW = Instant.parse("2026-11-20T12:00:00Z");

    @Autowired private JobOfferRepository offers;
    @Autowired private TransactionTemplate transactions;

    @Test
    void returnsOnlyTheOffersOfTheRequestedStatus() throws Exception {
        long author = accountId(verifiedAccount());
        long hidden = offer(author, "HIDDEN", NOW);
        long active = offer(author, "ACTIVE", NOW);
        long closed = offer(author, "CLOSED", NOW);

        List<Long> found = ids(offers.findAllByStatus(OfferStatus.HIDDEN, PageRequest.of(0, 100, Sort.by("id"))).getContent());

        assertThat(found).contains(hidden).doesNotContain(active, closed);
    }

    @Test
    void ordersByCreationDateAscendingAndDescending() throws Exception {
        long author = accountId(verifiedAccount());
        long oldest = offer(author, "HIDDEN", NOW.minusSeconds(3 * 3600));
        long middle = offer(author, "HIDDEN", NOW.minusSeconds(2 * 3600));
        long newest = offer(author, "HIDDEN", NOW.minusSeconds(3600));
        List<Long> ours = List.of(oldest, middle, newest);

        List<Long> ascending = ids(offers.findAllByStatus(OfferStatus.HIDDEN,
                PageRequest.of(0, 100, Sort.by("createdAt").and(Sort.by("id")))).getContent());
        List<Long> descending = ids(offers.findAllByStatus(OfferStatus.HIDDEN,
                PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")))).getContent());

        assertThat(ascending.stream().filter(ours::contains)).containsExactly(oldest, middle, newest);
        assertThat(descending.stream().filter(ours::contains)).containsExactly(newest, middle, oldest);
    }

    @Test
    void paginatesInTheDatabase() throws Exception {
        long author = accountId(verifiedAccount());
        offer(author, "HIDDEN", NOW);
        offer(author, "HIDDEN", NOW);
        offer(author, "HIDDEN", NOW);

        var page = offers.findAllByStatus(OfferStatus.HIDDEN, PageRequest.of(0, 2, Sort.by("id")));

        assertThat(page.getContent()).hasSize(2);
        assertThat(page.getTotalElements()).isGreaterThanOrEqualTo(3);
        assertThat(page.getTotalPages()).isGreaterThanOrEqualTo(2);
    }

    @Test
    void anStatusWithoutOffersReturnsAnEmptyPage() {
        jdbc.update("delete from offer_contact_reveals where offer_id in (select id from job_offers where status = 'WITHDRAWN')");
        jdbc.update("delete from job_applications where offer_id in (select id from job_offers where status = 'WITHDRAWN')");
        jdbc.update("delete from job_offers where status = 'WITHDRAWN'");

        assertThat(offers.findAllByStatus(OfferStatus.WITHDRAWN, PageRequest.of(0, 20, Sort.by("id"))).getContent()).isEmpty();
    }

    @Test
    void deliversTheAuthorAndTheCategoryAlreadyLoaded() throws Exception {
        String authorPhone = verifiedAccount();
        long author = accountId(authorPhone);
        long id = offer(author, "HIDDEN", NOW);

        // Fuera de toda transacción: si las relaciones fueran perezosas esto lanzaría LazyInitializationException.
        JobOffer found = offers.findAllByStatus(OfferStatus.HIDDEN, PageRequest.of(0, 100, Sort.by("id"))).getContent()
                .stream().filter(item -> item.getId() == id).findFirst().orElseThrow();

        assertThat(found.getAuthor().getFullName()).isEqualTo("Ana Torres");
        assertThat(found.getAuthor().getPhone()).isEqualTo(authorPhone);
        assertThat(found.getCategory().getName()).startsWith("Categoría listado");
    }

    // ---- bloqueo de escritura ------------------------------------------------------------------------------

    @Test
    void theWriteLockQueryReturnsTheOfferAndNothingForAnUnknownId() throws Exception {
        long author = accountId(verifiedAccount());
        long active = offer(author, "ACTIVE", NOW);

        var found = transactions.execute(status -> offers.findByIdForUpdate(active));
        var missing = transactions.execute(status -> offers.findByIdForUpdate(999_999_999L));

        assertThat(found).isPresent();
        assertThat(found.get().getStatus()).isEqualTo(OfferStatus.ACTIVE);
        assertThat(missing).isEmpty();
    }

    @Test
    void theWriteLockMakesASecondTransactionWaitUntilTheFirstEnds() throws Exception {
        long author = accountId(verifiedAccount());
        long active = offer(author, "ACTIVE", NOW);
        CountDownLatch locked = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);
        AtomicBoolean secondDone = new AtomicBoolean(false);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first = executor.submit(() -> transactions.executeWithoutResult(status -> {
                offers.findByIdForUpdate(active);
                locked.countDown();
                awaitQuietly(release);
            }));
            assertThat(locked.await(10, TimeUnit.SECONDS)).isTrue();
            Future<?> second = executor.submit(() -> transactions.executeWithoutResult(status -> {
                offers.findByIdForUpdate(active);
                secondDone.set(true);
            }));

            Thread.sleep(700);
            assertThat(secondDone).isFalse();
            release.countDown();
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);

            assertThat(secondDone).isTrue();
        } finally {
            release.countDown();
            executor.shutdownNow();
        }
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }

    // ---- datos --------------------------------------------------------------------------------------------

    private static List<Long> ids(List<JobOffer> found) {
        return found.stream().map(JobOffer::getId).toList();
    }

    private long accountId(String phone) {
        return jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone);
    }

    private long offer(long authorId, String status, Instant createdAt) {
        long categoryId = jdbc.queryForObject(
                "insert into offer_categories (active, created_at, name) values (true, now(), ?) returning id",
                Long.class, "Categoría listado " + System.nanoTime());
        categoryIds.add(categoryId);
        return jdbc.queryForObject("""
                insert into job_offers (flagged_for_review, author_id, category_id, created_at, updated_at, version, type,
                    status, title, description, responsibilities, municipality)
                values (false, ?, ?, ?, ?, 0, 'SERVICE', ?, 'Plomería', 'Descripción', 'Servicios', 'Puerto Asís')
                returning id""", Long.class, authorId, categoryId, Timestamp.from(createdAt), Timestamp.from(createdAt),
                status);
    }

    // ---- ofertas de una autora por tipo y estado -----------------------------------------------------------

    @Test
    void findsOnlyTheAuthorsOffersOfTheGivenTypeAndStatus() throws Exception {
        long author = accountId(verifiedAccount());
        long other = accountId(verifiedAccount());
        long activeJob = offer(author, "ACTIVE", NOW, "JOB");
        long activeService = offer(author, "ACTIVE", NOW, "SERVICE");
        long hiddenJob = offer(author, "HIDDEN", NOW, "JOB");
        long otherActiveJob = offer(other, "ACTIVE", NOW, "JOB");

        List<Long> found = ids(offers.findAllByAuthor_IdAndTypeAndStatus(author,
                co.brandon.bolsatrabajo.offers.domain.OfferType.JOB, OfferStatus.ACTIVE));

        assertThat(found).containsExactly(activeJob).doesNotContain(activeService, hiddenJob, otherActiveJob);
    }

    @Test
    void anAuthorWithoutMatchingOffersGetsAnEmptyList() throws Exception {
        long author = accountId(verifiedAccount());
        offer(author, "ACTIVE", NOW, "SERVICE");

        assertThat(offers.findAllByAuthor_IdAndTypeAndStatus(author,
                co.brandon.bolsatrabajo.offers.domain.OfferType.JOB, OfferStatus.ACTIVE)).isEmpty();
    }

    private long offer(long authorId, String status, Instant createdAt, String type) {
        long categoryId = jdbc.queryForObject(
                "insert into offer_categories (active, created_at, name) values (true, now(), ?) returning id",
                Long.class, "Categoría listado " + System.nanoTime());
        categoryIds.add(categoryId);
        return jdbc.queryForObject("""
                insert into job_offers (flagged_for_review, author_id, category_id, created_at, updated_at, version, type,
                    status, title, description, responsibilities, municipality)
                values (false, ?, ?, ?, ?, 0, ?, ?, 'Oferta', 'Descripción', 'Servicios', 'Puerto Asís')
                returning id""", Long.class, authorId, categoryId, Timestamp.from(createdAt), Timestamp.from(createdAt),
                type, status);
    }
}
