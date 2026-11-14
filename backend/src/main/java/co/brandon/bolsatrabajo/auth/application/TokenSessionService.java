package co.brandon.bolsatrabajo.auth.application;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Collection;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.auth.InvalidRefreshTokenException;
import co.brandon.bolsatrabajo.auth.dto.TokenPair;
import co.brandon.bolsatrabajo.auth.persistence.RefreshToken;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.security.JwtService;

@Service
public class TokenSessionService {
    private final RefreshTokenRepository repository;
    private final UserAccountRepository accounts;
    private final JwtService jwtService;
    private final Duration refreshTokenTtl;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    public TokenSessionService(RefreshTokenRepository repository, UserAccountRepository accounts, JwtService jwtService,
            @Value("${security.jwt.refresh-token-ttl:PT168H}") Duration refreshTokenTtl,
            Clock clock) {
        this.repository = repository;
        this.accounts = accounts;
        this.jwtService = jwtService;
        this.refreshTokenTtl = refreshTokenTtl;
        this.clock = clock;
    }

    /** Starts a session after the credentials have been authenticated by Spring Security. */
    public TokenPair login(String authenticatedSubject) {
        if (authenticatedSubject == null || authenticatedSubject.isBlank()) {
            throw new IllegalArgumentException("Authenticated subject is required");
        }
        return issue(authenticatedSubject, List.of());
    }

    public TokenPair login(String authenticatedSubject, Collection<String> roles) {
        if (authenticatedSubject == null || authenticatedSubject.isBlank()) {
            throw new IllegalArgumentException("Authenticated subject is required");
        }
        return issue(authenticatedSubject, roles);
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public TokenPair refresh(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidRefreshTokenException();
        }

        String hash = hash(rawToken);
        Instant now = clock.instant();
        RefreshToken current = repository.findByTokenHash(hash)
                .orElseThrow(InvalidRefreshTokenException::new);

        if (current.isRevoked()) {
            repository.revokeAllBySubject(current.getSubject());
            throw new InvalidRefreshTokenException();
        }
        if (!current.getExpiresAt().isAfter(now)) {
            throw new InvalidRefreshTokenException();
        }
        long accountId;
        try {
            accountId = Long.parseLong(current.getSubject());
        } catch (NumberFormatException exception) {
            repository.revokeAllBySubject(current.getSubject());
            throw new InvalidRefreshTokenException();
        }
        var account = accounts.findWithRolesById(accountId).orElse(null);
        if (account != null && account.restoreExpiredSuspension(now)) accounts.save(account);
        if (account == null || account.getStatus() != AccountStatus.ACTIVE || !account.isPhoneVerified()) {
            repository.revokeAllBySubject(current.getSubject());
            throw new InvalidRefreshTokenException();
        }
        if (repository.revokeIfActive(hash, now) != 1) {
            repository.revokeAllBySubject(current.getSubject());
            throw new InvalidRefreshTokenException();
        }

        return issue(current.getSubject(), account.getRoles().stream().map(AccountRole::name).toList());
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        Optional<RefreshToken> token = repository.findByTokenHash(hash(rawToken));
        token.filter(refreshToken -> !refreshToken.isRevoked())
                .ifPresent(refreshToken -> repository.revokeIfActive(hash(rawToken), clock.instant()));
    }

    @Transactional
    public void revokeAll(String subject) {
        repository.revokeAllBySubject(subject);
    }

    private TokenPair issue(String subject, Collection<String> roles) {
        String rawRefreshToken = generateRefreshToken();
        Instant now = clock.instant();
        repository.save(new RefreshToken(hash(rawRefreshToken), subject, now.plus(refreshTokenTtl), now));
        return new TokenPair(jwtService.createAccessToken(subject, roles), rawRefreshToken);
    }

    private String generateRefreshToken() {
        byte[] bytes = new byte[64];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
