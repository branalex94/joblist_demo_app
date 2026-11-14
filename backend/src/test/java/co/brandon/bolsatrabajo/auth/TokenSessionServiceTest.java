package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import co.brandon.bolsatrabajo.auth.application.TokenSessionService;
import co.brandon.bolsatrabajo.auth.dto.TokenPair;
import co.brandon.bolsatrabajo.auth.persistence.RefreshToken;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.security.JwtService;

@ExtendWith(MockitoExtension.class)
class TokenSessionServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");

    @Mock
    private RefreshTokenRepository repository;

    @Mock
    private UserAccountRepository accounts;

    @Mock
    private JwtService jwtService;

    private TokenSessionService service;

    @BeforeEach
    void setUp() {
        service = new TokenSessionService(repository, accounts, jwtService, Duration.ofDays(7),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void stubSessionIssue() {
        when(repository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.createAccessToken(anyString(), anyCollection()))
                .thenAnswer(invocation -> "access:" + invocation.getArgument(0));
    }

    @Test
    void loginIssuesSignedAccessTokenAndStoresOnlyRefreshHash() {
        stubSessionIssue();
        TokenPair pair = service.login("account-123");

        ArgumentCaptor<RefreshToken> token = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(token.capture());
        assertThat(pair.accessToken()).isEqualTo("access:account-123");
        assertThat(pair.refreshToken()).hasSize(86);
        assertThat(token.getValue().getTokenHash()).hasSize(64).isNotEqualTo(pair.refreshToken());
        assertThat(token.getValue().getSubject()).isEqualTo("account-123");
        assertThat(token.getValue().getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
    }

    @Test
    void refreshRotatesTokenAndReturnsNewPair() {
        stubSessionIssue();
        RefreshToken existing = new RefreshToken("stored-hash", "123", NOW.plusSeconds(60), NOW);
        UserAccount active = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        active.verifyPhone(NOW);
        when(accounts.findWithRolesById(123L)).thenReturn(Optional.of(active));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));
        when(repository.revokeIfActive(anyString(), any(Instant.class))).thenReturn(1);

        TokenPair rotated = service.refresh("old-opaque-token");

        assertThat(rotated.accessToken()).isEqualTo("access:123");
        assertThat(rotated.refreshToken()).isNotEqualTo("old-opaque-token");
        verify(repository).revokeIfActive(anyString(), any(Instant.class));
        verify(repository).save(any(RefreshToken.class));
    }

    @Test
    void suspendedAccountCannotRenewAndAllRefreshTokensAreRevoked() {
        RefreshToken existing = new RefreshToken("stored-hash", "123", NOW.plusSeconds(60), NOW);
        UserAccount suspended = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        suspended.verifyPhone(NOW);
        suspended.suspend(NOW.plusSeconds(1));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));
        when(accounts.findWithRolesById(123L)).thenReturn(Optional.of(suspended));

        assertThatThrownBy(() -> service.refresh("opaque-token"))
                .isInstanceOf(InvalidRefreshTokenException.class);
        verify(repository).revokeAllBySubject("123");
    }

    @Test
    void replayingRevokedRefreshTokenRevokesAllRemainingTokens() {
        RefreshToken revoked = new RefreshToken("stored-hash", "account-123", NOW.plusSeconds(60), NOW);
        revoked.revoke();
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> service.refresh("replayed-token"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(repository).revokeAllBySubject("account-123");
    }

    @Test
    void logoutRevokesPresentedRefreshToken() {
        RefreshToken existing = new RefreshToken("stored-hash", "account-123", NOW.plusSeconds(60), NOW);
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));
        when(repository.revokeIfActive(anyString(), any(Instant.class))).thenReturn(1);

        service.logout("opaque-token");

        verify(repository).revokeIfActive(anyString(), any(Instant.class));
    }
}
