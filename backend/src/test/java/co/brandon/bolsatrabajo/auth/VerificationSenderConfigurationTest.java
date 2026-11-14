package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import co.brandon.bolsatrabajo.auth.application.LoggingPhoneVerificationSender;
import co.brandon.bolsatrabajo.auth.application.PhoneVerificationSender;
import co.brandon.bolsatrabajo.auth.application.VerificationSenderConfiguration;

@ExtendWith(OutputCaptureExtension.class)
class VerificationSenderConfigurationTest {
    private static final String WARNING = "Canal de verificación provisional";

    @Test
    void logChannelReturnsTheLoggingSender() {
        assertThat(VerificationSenderConfiguration.create("log", true)).isInstanceOf(LoggingPhoneVerificationSender.class);
    }

    @Test
    void missingChannelFailsNamingTheVariableAndSupportedValues() {
        assertThatThrownBy(() -> VerificationSenderConfiguration.create(null, false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_VERIFICATION_SENDER")
                .hasMessageContaining("log");
        assertThatThrownBy(() -> VerificationSenderConfiguration.create("  ", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("APP_VERIFICATION_SENDER");
    }

    @Test
    void unknownChannelFailsListingSupportedValues() {
        assertThatThrownBy(() -> VerificationSenderConfiguration.create("carrier-pigeon", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("carrier-pigeon")
                .hasMessageContaining("Valores admitidos: log");
    }

    @Test
    void smsIsNotSupportedYet() {
        assertThatThrownBy(() -> VerificationSenderConfiguration.create("sms", false))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sms")
                .hasMessageContaining("Valores admitidos: log");
    }

    @Test
    void warnsAtStartupWhenLogChannelIsUsedOutsideLocalProfile(CapturedOutput output) {
        VerificationSenderConfiguration.create("log", false);

        assertThat(output.getOut()).contains("WARN").contains(WARNING).contains("NO se entregan automáticamente")
                .doesNotContain("VERIFICATION_CODE");
    }

    @Test
    void doesNotWarnInLocalProfile(CapturedOutput output) {
        VerificationSenderConfiguration.create("log", true);

        assertThat(output.getOut()).doesNotContain(WARNING);
    }

    @Test
    void nonLocalProfileWithoutPropertyDoesNotStart() {
        new ApplicationContextRunner()
                .withUserConfiguration(VerificationSenderConfiguration.class)
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("prod"))
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure()).hasRootCauseInstanceOf(IllegalStateException.class)
                            .rootCause().hasMessageContaining("APP_VERIFICATION_SENDER");
                });
    }

    @Test
    void nonLocalProfileWithLogChannelStarts() {
        new ApplicationContextRunner()
                .withUserConfiguration(VerificationSenderConfiguration.class)
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("prod"))
                .withPropertyValues("app.verification.sender=log")
                .run(context -> assertThat(context).hasSingleBean(PhoneVerificationSender.class)
                        .getBean(PhoneVerificationSender.class).isInstanceOf(LoggingPhoneVerificationSender.class));
    }

    @Test
    void localProfileWithChannelFromItsPropertiesStarts() {
        new ApplicationContextRunner()
                .withUserConfiguration(VerificationSenderConfiguration.class)
                .withInitializer(context -> context.getEnvironment().setActiveProfiles("local"))
                .withPropertyValues("app.verification.sender=log")
                .run(context -> assertThat(context).hasSingleBean(PhoneVerificationSender.class));
    }
}
