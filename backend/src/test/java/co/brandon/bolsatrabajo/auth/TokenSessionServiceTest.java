package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import co.brandon.bolsatrabajo.auth.application.TokenSessionService;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.dto.TokenPair;
import co.brandon.bolsatrabajo.auth.persistence.RefreshToken;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.security.JwtService;
import co.brandon.bolsatrabajo.security.PrivilegedSessionProperties;

@ExtendWith(MockitoExtension.class)
class TokenSessionServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    private static final Duration IDLE = Duration.ofMinutes(15);
    private static final Duration ABSOLUTE = Duration.ofHours(8);
    private static final PrivilegedSessionProperties PRIVILEGED = new PrivilegedSessionProperties(
            IDLE, ABSOLUTE, Duration.ofMinutes(5));

    @Mock
    private RefreshTokenRepository repository;

    @Mock
    private UserAccountRepository accounts;

    @Mock
    private JwtService jwtService;

    private TokenSessionService service;

    @BeforeEach
    void setUp() {
        service = serviceAt(NOW);
    }

    private TokenSessionService serviceAt(Instant now) {
        return new TokenSessionService(repository, accounts, jwtService, Duration.ofDays(7), PRIVILEGED,
                Clock.fixed(now, ZoneOffset.UTC));
    }

    private void stubSessionIssue() {
        when(repository.save(any(RefreshToken.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(jwtService.createAccessToken(anyString(), anyCollection()))
                .thenAnswer(invocation -> "access:" + invocation.getArgument(0));
    }

    private static UserAccount activeAccount(AccountRole... roles) {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        account.verifyPhone(NOW);
        for (AccountRole role : roles) {
            account.grantRole(role, NOW);
        }
        return account;
    }

    /** Una credencial emitida en {@code issuedAt} dentro de una sesión iniciada en {@code startedAt}. */
    private static RefreshToken token(Instant issuedAt, Instant startedAt, Instant expiresAt) {
        return new RefreshToken("stored-hash", "123", expiresAt, issuedAt, startedAt);
    }

    private RefreshToken refreshAt(Instant now, RefreshToken existing, UserAccount account) {
        stubSessionIssue();
        when(accounts.findWithRolesById(123L)).thenReturn(Optional.of(account));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));
        when(repository.revokeIfActive(anyString(), any(Instant.class))).thenReturn(1);

        serviceAt(now).refresh("old-opaque-token");

        ArgumentCaptor<RefreshToken> saved = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(saved.capture());
        return saved.getValue();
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
        assertThat(token.getValue().getSessionStartedAt()).isEqualTo(NOW);
    }

    @Test
    void refreshRotatesTokenAndReturnsNewPair() {
        stubSessionIssue();
        RefreshToken existing = token(NOW, NOW, NOW.plusSeconds(60));
        UserAccount active = activeAccount();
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
        RefreshToken existing = token(NOW, NOW, NOW.plusSeconds(60));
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
        RefreshToken revoked = new RefreshToken("stored-hash", "account-123", NOW.plusSeconds(60), NOW, NOW);
        revoked.revoke();
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(revoked));

        assertThatThrownBy(() -> service.refresh("replayed-token"))
                .isInstanceOf(InvalidRefreshTokenException.class);

        verify(repository).revokeAllBySubject("account-123");
    }

    @Test
    void logoutRevokesPresentedRefreshToken() {
        RefreshToken existing = new RefreshToken("stored-hash", "account-123", NOW.plusSeconds(60), NOW, NOW);
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(existing));
        when(repository.revokeIfActive(anyString(), any(Instant.class))).thenReturn(1);

        service.logout("opaque-token");

        verify(repository).revokeIfActive(anyString(), any(Instant.class));
    }

    // --- Sesión de cuentas privilegiadas ---

    @Test
    void privilegedLoginExpiresAfterTheIdleTimeoutAndStartsTheSession() {
        stubSessionIssue();

        service.login("123", List.of("ADMIN"));

        ArgumentCaptor<RefreshToken> token = ArgumentCaptor.forClass(RefreshToken.class);
        verify(repository).save(token.capture());
        assertThat(token.getValue().getExpiresAt()).isEqualTo(NOW.plus(IDLE));
        assertThat(token.getValue().getSessionStartedAt()).isEqualTo(NOW);
    }

    @Test
    void activePrivilegedSessionRenewsAndSlidesTheIdleWindow() {
        Instant started = NOW.minus(Duration.ofHours(2));
        Instant issued = NOW.minus(Duration.ofMinutes(10));

        RefreshToken rotated = refreshAt(NOW, token(issued, started, issued.plus(IDLE)), activeAccount(AccountRole.ADMIN));

        assertThat(rotated.getExpiresAt()).isEqualTo(NOW.plus(IDLE));
        assertThat(rotated.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void rotationKeepsTheOriginalSessionStart() {
        Instant started = NOW.minus(Duration.ofHours(3));
        Instant issued = NOW.minus(Duration.ofMinutes(1));

        RefreshToken rotated = refreshAt(NOW, token(issued, started, issued.plus(IDLE)),
                activeAccount(AccountRole.MODERATOR));

        assertThat(rotated.getSessionStartedAt()).isEqualTo(started);
    }

    @Test
    void refreshCredentialNeverOutlivesTheAbsoluteCap() {
        Instant started = NOW.minus(ABSOLUTE).plus(Duration.ofMinutes(5));
        Instant issued = NOW.minus(Duration.ofMinutes(1));

        RefreshToken rotated = refreshAt(NOW, token(issued, started, issued.plus(IDLE)), activeAccount(AccountRole.ADMIN));

        assertThat(rotated.getExpiresAt()).isEqualTo(started.plus(ABSOLUTE)).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
    }

    @Test
    void privilegedSessionIsRejectedAfterTheIdleTimeoutWithoutRevokingOtherSessions() {
        // El token vencido por inactividad (la credencial ya venció).
        Instant issued = NOW.minus(IDLE).minusSeconds(1);
        RefreshToken stale = token(issued, issued, issued.plus(IDLE));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(stale));

        assertThatThrownBy(() -> service.refresh("opaque-token")).isInstanceOf(InvalidRefreshTokenException.class);

        verify(repository, never()).revokeAllBySubject(anyString());
        verify(repository, never()).save(any(RefreshToken.class));
    }

    @Test
    void privilegedSessionIsRejectedWhenTheAbsoluteCapPasses() {
        Instant started = NOW.minus(ABSOLUTE).minusSeconds(1);
        Instant issued = NOW.minus(Duration.ofMinutes(1));
        // Una credencial con vigencia por delante, como las emitidas por el código anterior.
        RefreshToken active = token(issued, started, NOW.plus(Duration.ofDays(1)));
        when(accounts.findWithRolesById(123L)).thenReturn(Optional.of(activeAccount(AccountRole.ADMIN)));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(active));

        assertThatThrownBy(() -> service.refresh("opaque-token")).isInstanceOf(InvalidRefreshTokenException.class);

        verify(repository, never()).revokeAllBySubject(anyString());
        verify(repository, never()).revokeIfActive(anyString(), any(Instant.class));
        verify(repository, never()).save(any(RefreshToken.class));
    }

    @Test
    void promotedAccountWithAnOldCommonUserCredentialIsRejected() {
        // Credencial de 7 días emitida hace 20 minutos, cuando la cuenta aún era de usuario común.
        Instant issued = NOW.minus(Duration.ofMinutes(20));
        RefreshToken common = token(issued, issued, issued.plus(Duration.ofDays(7)));
        when(accounts.findWithRolesById(123L)).thenReturn(Optional.of(activeAccount(AccountRole.MODERATOR)));
        when(repository.findByTokenHash(anyString())).thenReturn(Optional.of(common));

        assertThatThrownBy(() -> service.refresh("opaque-token")).isInstanceOf(InvalidRefreshTokenException.class);

        verify(repository, never()).revokeAllBySubject(anyString());
        verify(repository, never()).save(any(RefreshToken.class));
    }

    @Test
    void nonPrivilegedAccountKeepsTheSevenDayWindowWithoutAbsoluteCap() {
        Instant started = NOW.minus(Duration.ofDays(30));
        Instant issued = NOW.minus(Duration.ofDays(2));

        RefreshToken rotated = refreshAt(NOW, token(issued, started, issued.plus(Duration.ofDays(7))), activeAccount());

        assertThat(rotated.getExpiresAt()).isEqualTo(NOW.plus(Duration.ofDays(7)));
        assertThat(rotated.getSessionStartedAt()).isEqualTo(started);
    }

    @Test
    void sessionStartedBeforeTheCapExistedUsesItsCreationInstantAsStart() {
        // La migración V3 copia created_at en session_started_at: ambos son iguales y la sesión sigue las reglas normales.
        Instant created = NOW.minus(Duration.ofMinutes(3));

        RefreshToken rotated = refreshAt(NOW, token(created, created, created.plus(IDLE)),
                activeAccount(AccountRole.ADMIN));

        assertThat(rotated.getSessionStartedAt()).isEqualTo(created);
        assertThat(rotated.getExpiresAt()).isEqualTo(NOW.plus(IDLE));
    }
}
