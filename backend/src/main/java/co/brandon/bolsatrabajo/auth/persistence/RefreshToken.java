package co.brandon.bolsatrabajo.auth.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "token_hash", nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false, length = 160)
    private String subject;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Instante del login que originó esta cadena de rotaciones; no cambia al renovar. */
    @Column(name = "session_started_at", nullable = false)
    private Instant sessionStartedAt;

    @Column(nullable = false)
    private boolean revoked;

    protected RefreshToken() {}

    public RefreshToken(String tokenHash, String subject, Instant expiresAt, Instant createdAt,
            Instant sessionStartedAt) {
        this.tokenHash = tokenHash;
        this.subject = subject;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
        this.sessionStartedAt = sessionStartedAt;
    }

    public Long getId() { return id; }
    public String getTokenHash() { return tokenHash; }
    public String getSubject() { return subject; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getSessionStartedAt() { return sessionStartedAt; }
    public boolean isRevoked() { return revoked; }
    public void revoke() { this.revoked = true; }
}
