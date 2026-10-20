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

import io.jsonwebtoken.Jwts;

class JwtServiceTest {
    @Test
    void signsAccessTokenWithConfiguredExpiry() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keys = generator.generateKeyPair();
        Instant now = Instant.parse("2026-10-20T12:00:00Z");
        JwtService service = new JwtService(keys.getPrivate(), keys.getPublic(), Duration.ofHours(1),
                Clock.fixed(now, ZoneOffset.UTC));

        String token = service.createAccessToken("account-123");
        var claims = Jwts.parser().verifyWith(keys.getPublic())
                .clock(() -> Date.from(now))
                .build().parseSignedClaims(token).getPayload();

        assertThat(claims.getSubject()).isEqualTo("account-123");
        assertThat(claims.getIssuedAt()).isEqualTo(Date.from(now));
        assertThat(claims.getExpiration()).isEqualTo(Date.from(now.plus(Duration.ofHours(1))));
        assertThat(service.isValid(token)).isTrue();
        assertThat(service.isValid(token + "tampered")).isFalse();
    }

    @Test
    void accessTokenCarriesOnlyTheRolesProvidedByTheServer() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair keys = generator.generateKeyPair();
        JwtService service = new JwtService(keys.getPrivate(), keys.getPublic(), Duration.ofHours(1),
                Clock.systemUTC());

        String token = service.createAccessToken("42", List.of("USER", "EMPLOYER"));

        assertThat(service.roles(token)).containsExactly("USER", "EMPLOYER");
        assertThat(service.roles(service.createAccessToken("43"))).isEmpty();
    }
}
