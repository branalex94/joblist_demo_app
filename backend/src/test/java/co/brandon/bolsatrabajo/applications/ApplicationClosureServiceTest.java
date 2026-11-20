package co.brandon.bolsatrabajo.applications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.applications.application.ApplicationClosureService;
import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;
import co.brandon.bolsatrabajo.applications.domain.JobApplication;
import co.brandon.bolsatrabajo.applications.persistence.JobApplicationRepository;

@ExtendWith(MockitoExtension.class)
class ApplicationClosureServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-20T12:00:00Z");

    @Mock private JobApplicationRepository applications;

    @Test
    void closesTheSubmittedAndInReviewApplicationsTheRepositoryReturns() {
        JobApplication submitted = new JobApplication(null, null, NOW);
        JobApplication inReview = new JobApplication(null, null, NOW);
        inReview.updateStatus(ApplicationStatus.IN_REVIEW);
        when(applications.findAllByOffer_IdAndStatusIn(9L,
                List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.IN_REVIEW)))
                .thenReturn(List.of(submitted, inReview));

        int closed = new ApplicationClosureService(applications).closeOpenApplications(9L);

        assertThat(closed).isEqualTo(2);
        assertThat(submitted.getStatus()).isEqualTo(ApplicationStatus.CLOSED);
        assertThat(inReview.getStatus()).isEqualTo(ApplicationStatus.CLOSED);
    }

    @Test
    void onlyAsksForTheOpenStatesSoApplicationsWithAnOutcomeAreNeverLoaded() {
        when(applications.findAllByOffer_IdAndStatusIn(9L,
                List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.IN_REVIEW))).thenReturn(List.of());

        new ApplicationClosureService(applications).closeOpenApplications(9L);

        verify(applications).findAllByOffer_IdAndStatusIn(9L,
                List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.IN_REVIEW));
        verifyNoMoreInteractions(applications);
    }

    @Test
    void anOfferWithoutOpenApplicationsClosesNothing() {
        when(applications.findAllByOffer_IdAndStatusIn(9L,
                List.of(ApplicationStatus.SUBMITTED, ApplicationStatus.IN_REVIEW))).thenReturn(List.of());

        assertThat(new ApplicationClosureService(applications).closeOpenApplications(9L)).isZero();
    }

    @Test
    void canOnlyRunInsideTheTransactionThatClosesTheOffer() throws NoSuchMethodException {
        Method method = ApplicationClosureService.class.getMethod("closeOpenApplications", long.class);

        assertThat(method.getAnnotation(Transactional.class).propagation()).isEqualTo(Propagation.MANDATORY);
    }
}
