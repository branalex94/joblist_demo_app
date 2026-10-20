package co.brandon.bolsatrabajo.auth.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(name = "verification_codes", uniqueConstraints = @UniqueConstraint(
        name = "uk_verification_phone_purpose", columnNames = {"phone", "purpose"}))
public class VerificationCode {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 16)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private VerificationPurpose purpose;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Column(name = "window_started_at", nullable = false)
    private Instant windowStartedAt;

    @Column(name = "last_sent_at", nullable = false)
    private Instant lastSentAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "send_count", nullable = false)
    private int sendCount;

    protected VerificationCode() {}

    public VerificationCode(String phone, VerificationPurpose purpose, String codeHash,
            Instant now, Instant expiresAt) {
        this.phone = phone;
        this.purpose = purpose;
        this.codeHash = codeHash;
        this.windowStartedAt = now;
        this.lastSentAt = now;
        this.expiresAt = expiresAt;
        this.attemptCount = 0;
        this.sendCount = 1;
    }

    public boolean isWithinResendWindow(Instant now) {
        return windowStartedAt.isAfter(now.minusSeconds(900));
    }

    public void resend(String codeHash, Instant now, Instant newExpiry) {
        if (!isWithinResendWindow(now)) {
            windowStartedAt = now;
            sendCount = 0;
        }
        codeHashValue(codeHash);
        lastSentAt = now;
        expiresAt = newExpiry;
        attemptCount = 0;
        sendCount++;
    }

    private void codeHashValue(String value) { this.codeHash = value; }

    public void countAttempt() { attemptCount++; }
    public Long getId() { return id; }
    public String getPhone() { return phone; }
    public VerificationPurpose getPurpose() { return purpose; }
    public String getCodeHash() { return codeHash; }
    public Instant getWindowStartedAt() { return windowStartedAt; }
    public Instant getLastSentAt() { return lastSentAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public int getAttemptCount() { return attemptCount; }
    public int getSendCount() { return sendCount; }
}
