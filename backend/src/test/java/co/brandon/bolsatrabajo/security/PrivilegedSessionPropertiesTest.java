package co.brandon.bolsatrabajo.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class PrivilegedSessionPropertiesTest {
    /** Un contexto con la conversión de duraciones («PT15M») que Spring Boot registra al arrancar. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(context -> context.getBeanFactory()
                    .setConversionService(ApplicationConversionService.getSharedInstance()))
            .withBean(PrivilegedSessionProperties.class);

    private static final Duration IDLE = Duration.ofMinutes(15);
    private static final Duration ABSOLUTE = Duration.ofHours(8);
    private static final Duration ACCESS = Duration.ofMinutes(5);

    @Test
    void validValuesAreExposed() {
        PrivilegedSessionProperties properties = new PrivilegedSessionProperties(IDLE, ABSOLUTE, ACCESS);

        assertThat(properties.idleTimeout()).isEqualTo(IDLE);
        assertThat(properties.absoluteLifetime()).isEqualTo(ABSOLUTE);
        assertThat(properties.accessTokenTtl()).isEqualTo(ACCESS);
    }

    @Test
    void defaultsApplyWhenThePropertiesAreMissing() {
        runner.run(context -> {
            PrivilegedSessionProperties properties = context.getBean(PrivilegedSessionProperties.class);
            assertThat(properties.idleTimeout()).isEqualTo(Duration.ofMinutes(15));
            assertThat(properties.absoluteLifetime()).isEqualTo(Duration.ofHours(8));
            assertThat(properties.accessTokenTtl()).isEqualTo(Duration.ofMinutes(5));
        });
    }

    @Test
    void configuredValuesAreReadFromTheEnvironment() {
        runner.withPropertyValues(
                "security.session.privileged.idle-timeout=PT1M",
                "security.session.privileged.absolute-lifetime=PT2H",
                "security.session.privileged.access-token-ttl=PT30S").run(context -> {
            PrivilegedSessionProperties properties = context.getBean(PrivilegedSessionProperties.class);
            assertThat(properties.idleTimeout()).isEqualTo(Duration.ofMinutes(1));
            assertThat(properties.absoluteLifetime()).isEqualTo(Duration.ofHours(2));
            assertThat(properties.accessTokenTtl()).isEqualTo(Duration.ofSeconds(30));
        });
    }

    @Test
    void incoherentConfiguredValuesStopTheStartup() {
        runner.withPropertyValues(
                "security.session.privileged.idle-timeout=PT1M",
                "security.session.privileged.access-token-ttl=PT5M").run(context ->
                assertThat(context).hasFailed());
    }

    @Test
    void nonPositiveValuesAreRejectedNamingTheProperty() {
        assertThatThrownBy(() -> new PrivilegedSessionProperties(Duration.ZERO, ABSOLUTE, ACCESS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("idle-timeout");
        assertThatThrownBy(() -> new PrivilegedSessionProperties(IDLE, Duration.ofMinutes(-1), ACCESS))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("absolute-lifetime");
        assertThatThrownBy(() -> new PrivilegedSessionProperties(IDLE, ABSOLUTE, Duration.ZERO))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("access-token-ttl");
    }

    @Test
    void idleTimeoutMustExceedTheAccessTokenLifetime() {
        assertThatThrownBy(() -> new PrivilegedSessionProperties(ACCESS, ABSOLUTE, ACCESS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("idle-timeout").hasMessageContaining("access-token-ttl");
        assertThatThrownBy(() -> new PrivilegedSessionProperties(Duration.ofMinutes(1), ABSOLUTE, ACCESS))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void absoluteLifetimeCannotBeShorterThanTheIdleTimeout() {
        assertThatThrownBy(() -> new PrivilegedSessionProperties(IDLE, Duration.ofMinutes(10), ACCESS))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("absolute-lifetime").hasMessageContaining("idle-timeout");
        assertThat(new PrivilegedSessionProperties(IDLE, IDLE, ACCESS).absoluteLifetime()).isEqualTo(IDLE);
    }

    @Test
    void onlyAdminAndModeratorArePrivileged() {
        assertThat(PrivilegedSessionProperties.isPrivileged(List.of("ADMIN"))).isTrue();
        assertThat(PrivilegedSessionProperties.isPrivileged(List.of("USER", "MODERATOR"))).isTrue();
        assertThat(PrivilegedSessionProperties.isPrivileged(List.of("USER", "EMPLOYER"))).isFalse();
        assertThat(PrivilegedSessionProperties.isPrivileged(List.of())).isFalse();
    }
}
