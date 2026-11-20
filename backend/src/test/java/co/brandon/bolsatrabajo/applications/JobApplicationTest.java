package co.brandon.bolsatrabajo.applications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import co.brandon.bolsatrabajo.applications.domain.ApplicationStatus;
import co.brandon.bolsatrabajo.applications.domain.JobApplication;

class JobApplicationTest {
    private static final Instant NOW = Instant.parse("2026-11-20T12:00:00Z");

    private static JobApplication applicationIn(ApplicationStatus status) {
        JobApplication application = new JobApplication(null, null, NOW);
        // Los estados de origen se alcanzan por las transiciones reales o, para los terminales, directamente.
        switch (status) {
            case SUBMITTED -> { }
            case IN_REVIEW -> application.updateStatus(ApplicationStatus.IN_REVIEW);
            case ACCEPTED -> application.updateStatus(ApplicationStatus.ACCEPTED);
            case REJECTED -> application.updateStatus(ApplicationStatus.REJECTED);
            case WITHDRAWN, CLOSED -> org.springframework.test.util.ReflectionTestUtils.setField(application, "status", status);
        }
        return application;
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"SUBMITTED", "IN_REVIEW"})
    void closeWithOfferClosesAnOpenApplication(ApplicationStatus open) {
        JobApplication application = applicationIn(open);

        application.closeWithOffer();

        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.CLOSED);
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"ACCEPTED", "REJECTED", "WITHDRAWN", "CLOSED"})
    void closeWithOfferLeavesAnApplicationThatAlreadyHasAnOutcomeUntouched(ApplicationStatus settled) {
        JobApplication application = applicationIn(settled);

        application.closeWithOffer();

        assertThat(application.getStatus()).isEqualTo(settled);
    }

    @Test
    void closingTwiceIsHarmless() {
        JobApplication application = applicationIn(ApplicationStatus.SUBMITTED);

        application.closeWithOffer();
        application.closeWithOffer();

        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.CLOSED);
    }

    @ParameterizedTest
    @EnumSource(value = ApplicationStatus.class, names = {"SUBMITTED", "IN_REVIEW"})
    void theCompanyCannotSetClosedByHand(ApplicationStatus open) {
        JobApplication application = applicationIn(open);

        assertThatThrownBy(() -> application.updateStatus(ApplicationStatus.CLOSED))
                .isInstanceOf(IllegalStateException.class);
        assertThat(application.getStatus()).isEqualTo(open);
    }

    @ParameterizedTest
    @EnumSource(ApplicationStatus.class)
    void aClosedApplicationCannotMoveToAnyStatus(ApplicationStatus target) {
        JobApplication application = applicationIn(ApplicationStatus.CLOSED);

        assertThatThrownBy(() -> application.updateStatus(target)).isInstanceOf(IllegalStateException.class);
        assertThat(application.getStatus()).isEqualTo(ApplicationStatus.CLOSED);
    }
}
