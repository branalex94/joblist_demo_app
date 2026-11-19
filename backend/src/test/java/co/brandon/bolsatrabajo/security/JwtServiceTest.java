package co.brandon.bolsatrabajo.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;

class JwtServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    private static final PrivilegedSessionProperties PRIVILEGED = new PrivilegedSessionProperties(
            Duration.ofMinutes(15), Duration.ofHours(8), Duration.ofMinutes(5));

    private static KeyPair keys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        return generator.generateKeyPair();
    }

    private static JwtService service(KeyPair keys, Clock clock) {
        return new JwtService(keys.getPrivate(), keys.getPublic(), Duration.ofHours(1), PRIVILEGED, clock);
    }

    private static Claims claims(KeyPair keys, String token) {
        return Jwts.parser().verifyWith(keys.getPublic()).clock(() -> Date.from(NOW))
                .build().parseSignedClaims(token).getPayload();
    }

    @Test
    void signsAccessTokenWithConfiguredExpiry() throws Exception {
        KeyPair keys = keys();
        JwtService service = service(keys, Clock.fixed(NOW, ZoneOffset.UTC));

        String token = service.createAccessToken("account-123");
        var claims = claims(keys, token);

        assertThat(claims.getSubject()).isEqualTo("account-123");
        assertThat(claims.getIssuedAt()).isEqualTo(Date.from(NOW));
        assertThat(claims.getExpiration()).isEqualTo(Date.from(NOW.plus(Duration.ofHours(1))));
        assertThat(service.isValid(token)).isTrue();
        assertThat(service.isValid(token + "tampered")).isFalse();
    }

    @Test
    void accessTokenCarriesOnlyTheRolesProvidedByTheServer() throws Exception {
        KeyPair keys = keys();
        JwtService service = service(keys, Clock.systemUTC());

        String token = service.createAccessToken("42", List.of("USER", "EMPLOYER"));

        assertThat(service.roles(token)).containsExactly("USER", "EMPLOYER");
        assertThat(service.roles(service.createAccessToken("43"))).isEmpty();
    }

    @Test
    void privilegedAccountsGetTheShortAccessTokenLifetime() throws Exception {
        KeyPair keys = keys();
        JwtService service = service(keys, Clock.fixed(NOW, ZoneOffset.UTC));

        for (List<String> roles : List.of(List.of("ADMIN"), List.of("MODERATOR"), List.of("USER", "ADMIN"))) {
            assertThat(claims(keys, service.createAccessToken("1", roles)).getExpiration())
                    .as("roles %s", roles).isEqualTo(Date.from(NOW.plus(Duration.ofMinutes(5))));
        }
    }

    @Test
    void nonPrivilegedAccountsKeepTheOneHourLifetime() throws Exception {
        KeyPair keys = keys();
        JwtService service = service(keys, Clock.fixed(NOW, ZoneOffset.UTC));

        for (List<String> roles : List.of(List.<String>of(), List.of("USER"), List.of("USER", "EMPLOYER"))) {
            assertThat(claims(keys, service.createAccessToken("1", roles)).getExpiration())
                    .as("roles %s", roles).isEqualTo(Date.from(NOW.plus(Duration.ofHours(1))));
        }
    }
}
