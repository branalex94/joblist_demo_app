package co.brandon.bolsatrabajo.security;

import java.security.PrivateKey;
import java.security.PublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Collection;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;

@Service
public class JwtService {
    private final PrivateKey privateKey;
    private final PublicKey publicKey;
    private final Duration accessTokenTtl;
    private final PrivilegedSessionProperties privilegedSession;
    private final Clock clock;

    public JwtService(PrivateKey privateKey, PublicKey publicKey,
            @Value("${security.jwt.access-token-ttl:PT1H}") Duration accessTokenTtl,
            PrivilegedSessionProperties privilegedSession,
            Clock clock) {
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.accessTokenTtl = accessTokenTtl;
        this.privilegedSession = privilegedSession;
        this.clock = clock;
    }

    public String createAccessToken(String subject) {
        return createAccessToken(subject, List.of());
    }

    public String createAccessToken(String subject, Collection<String> roles) {
        Instant issuedAt = clock.instant();
        Duration ttl = PrivilegedSessionProperties.isPrivileged(roles)
                ? privilegedSession.accessTokenTtl()
                : accessTokenTtl;
        return Jwts.builder()
                .subject(subject)
                .claim("roles", List.copyOf(roles))
                .issuedAt(Date.from(issuedAt))
                .expiration(Date.from(issuedAt.plus(ttl)))
                .signWith(privateKey)
                .compact();
    }

    public String subject(String token) {
        return claims(token).getSubject();
    }

    public boolean isValid(String token) {
        try {
            return claims(token).getSubject() != null;
        } catch (JwtException | IllegalArgumentException exception) {
            return false;
        }
    }

    public List<String> roles(String token) {
        Object value = claims(token).get("roles");
        if (!(value instanceof List<?> values)) {
            return List.of();
        }
        return values.stream().filter(String.class::isInstance).map(String.class::cast).toList();
    }

    private Claims claims(String token) {
        return Jwts.parser()
                .verifyWith(publicKey)
                .clock(() -> Date.from(clock.instant()))
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
