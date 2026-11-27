package co.brandon.bolsatrabajo.applications;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;

import co.brandon.bolsatrabajo.ApiContractIntegrationTest;
import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;
import co.brandon.bolsatrabajo.applications.domain.JobApplication;
import co.brandon.bolsatrabajo.applications.persistence.JobApplicationRepository;

/**
 * La consulta de postulaciones por oferta y estados contra PostgreSQL real: solo devuelve las de esa oferta en los
 * estados pedidos. Ambos parámetros llevan siempre valor (el id de la oferta y la lista de estados).
 */
class JobApplicationRepositoryIntegrationTest extends ApiContractIntegrationTest {
    private static final List<ApplicationStatus> OPEN = List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.IN_REVIEW);

    @Autowired private JobApplicationRepository applications;

    @Test
    void anOfferWithoutApplicationsReturnsNothing() throws Exception {
        long offer = serviceOffer(accountId(verifiedAccount()));

        assertThat(applications.findAllByOffer_IdAndStatusIn(offer, OPEN)).isEmpty();
    }

    @Test
    void returnsOnlyTheApplicationsInTheRequestedStatesOfThatOffer() throws Exception {
        long author = accountId(verifiedAccount());
        long offer = serviceOffer(author);
        long otherOffer = serviceOffer(author);
        long submitted = application(offer, accountId(verifiedAccount()), "SUBMITTED");
        long inReview = application(offer, accountId(verifiedAccount()), "IN_REVIEW");
        application(offer, accountId(verifiedAccount()), "ACCEPTED");
        application(offer, accountId(verifiedAccount()), "REJECTED");
        application(offer, accountId(verifiedAccount()), "WITHDRAWN");
        application(offer, accountId(verifiedAccount()), "CLOSED");
        application(otherOffer, accountId(verifiedAccount()), "SUBMITTED");

        assertThat(applications.findAllByOffer_IdAndStatusIn(offer, OPEN)).extracting(JobApplication::getId)
                .containsExactlyInAnyOrder(submitted, inReview);
    }

    @Test
    void aSingleStateListFindsOnlyThatState() throws Exception {
        long offer = serviceOffer(accountId(verifiedAccount()));
        application(offer, accountId(verifiedAccount()), "SUBMITTED");
        long closed = application(offer, accountId(verifiedAccount()), "CLOSED");

        assertThat(applications.findAllByOffer_IdAndStatusIn(offer, List.of(ApplicationStatus.CLOSED)))
                .extracting(JobApplication::getId).containsExactly(closed);
    }

    @Test
    void theFilteredQueryReturnsOnlyThatPersonsApplicationToThatOffer() throws Exception {
        long author = accountId(verifiedAccount());
        long offer = serviceOffer(author);
        long otherOffer = serviceOffer(author);
        long applicant = accountId(verifiedAccount());
        long mine = application(offer, applicant, "SUBMITTED");
        application(otherOffer, applicant, "SUBMITTED");
        application(offer, accountId(verifiedAccount()), "SUBMITTED");

        assertThat(applications.findAllByApplicant_IdAndOffer_Id(applicant, offer, PageRequest.of(0, 1)).getContent())
                .extracting(JobApplication::getId).containsExactly(mine);
    }

    @Test
    void theFilteredQueryIsEmptyWhenThePersonNeverApplied() throws Exception {
        long offer = serviceOffer(accountId(verifiedAccount()));
        application(offer, accountId(verifiedAccount()), "SUBMITTED");

        var page = applications.findAllByApplicant_IdAndOffer_Id(accountId(verifiedAccount()), offer, PageRequest.of(0, 1));

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isZero();
    }

    @Test
    void theFilteredQueryFindsAnAcceptedApplicationOnAClosedOffer() throws Exception {
        long author = accountId(verifiedAccount());
        long offer = serviceOffer(author);
        long applicant = accountId(verifiedAccount());
        long accepted = application(offer, applicant, "ACCEPTED");
        jdbc.update("update job_offers set status = 'CLOSED' where id = ?", offer);

        assertThat(applications.findAllByApplicant_IdAndOffer_Id(applicant, offer, PageRequest.of(0, 1)).getContent())
                .extracting(JobApplication::getId).containsExactly(accepted);
    }

    // ---- datos --------------------------------------------------------------------------------------------

    private long accountId(String phone) {
        return jdbc.queryForObject("select id from user_accounts where phone = ?", Long.class, phone);
    }

    private long serviceOffer(long authorId) {
        long categoryId = jdbc.queryForObject(
                "insert into offer_categories (active, created_at, name) values (true, now(), ?) returning id",
                Long.class, "Categoría postulaciones " + System.nanoTime());
        categoryIds.add(categoryId);
        return jdbc.queryForObject("""
                insert into job_offers (flagged_for_review, author_id, category_id, created_at, updated_at, version, type,
                    status, title, description, responsibilities, municipality)
                values (false, ?, ?, now(), now(), 0, 'SERVICE', 'ACTIVE', 'Plomería', 'Descripción', 'Servicios',
                    'Puerto Asís')
                returning id""", Long.class, authorId, categoryId);
    }

    private long application(long offerId, long applicantId, String status) {
        return jdbc.queryForObject("""
                insert into job_applications (applicant_id, applied_at, offer_id, version, status)
                values (?, now(), ?, 0, ?) returning id""", Long.class, applicantId, offerId, status);
    }
}
