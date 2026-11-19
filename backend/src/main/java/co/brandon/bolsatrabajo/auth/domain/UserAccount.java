package co.brandon.bolsatrabajo.auth.domain;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.JoinColumn;

@Entity
@Table(name = "user_accounts")
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 120)
    private String fullName;

    @Column(nullable = false, unique = true, length = 16)
    private String phone;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(name = "phone_verified", nullable = false)
    private boolean phoneVerified;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private AccountStatus status = AccountStatus.PENDING_VERIFICATION;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "terms_accepted_at")
    private Instant termsAcceptedAt;

    @Column(name = "suspended_until")
    private Instant suspendedUntil;

    @Column(name = "suspension_reason", length = 1000)
    private String suspensionReason;

    @ElementCollection
    @CollectionTable(name = "account_roles", joinColumns = @JoinColumn(name = "account_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false, length = 32)
    private Set<AccountRole> roles = new HashSet<>();

    protected UserAccount() {}

    public UserAccount(String fullName, String phone, String passwordHash, Instant now) {
        this(fullName, phone, passwordHash, now, true);
    }

    public UserAccount(String fullName, String phone, String passwordHash, Instant now, boolean termsAccepted) {
        this.fullName = fullName;
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.status = AccountStatus.PENDING_VERIFICATION;
        this.roles.add(AccountRole.USER);
        this.createdAt = now;
        this.updatedAt = now;
        this.termsAcceptedAt = termsAccepted ? now : null;
    }

    public void verifyPhone(Instant now) {
        this.phoneVerified = true;
        this.status = AccountStatus.ACTIVE;
        this.updatedAt = now;
    }

    public void updateProfile(String fullName, Instant now) {
        this.fullName = fullName;
        this.updatedAt = now;
    }

    public void changePassword(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.updatedAt = now;
    }

    public void suspend(Instant now) {
        suspend(now, null, null);
    }

    public void suspend(Instant now, Instant until, String reason) {
        this.status = AccountStatus.SUSPENDED;
        this.suspendedUntil = until;
        this.suspensionReason = reason;
        this.updatedAt = now;
    }

    public boolean restoreExpiredSuspension(Instant now) {
        if (status != AccountStatus.SUSPENDED || suspendedUntil == null || suspendedUntil.isAfter(now)) return false;
        status = AccountStatus.ACTIVE;
        suspendedUntil = null;
        suspensionReason = null;
        updatedAt = now;
        return true;
    }

    public void setStatus(AccountStatus status, Instant now) {
        this.status = status;
        if (status != AccountStatus.SUSPENDED) {
            this.suspendedUntil = null;
            this.suspensionReason = null;
        }
        this.updatedAt = now;
    }

    public void grantRole(AccountRole role, Instant now) {
        this.roles.add(role);
        this.updatedAt = now;
    }

    public void revokeRole(AccountRole role, Instant now) {
        this.roles.remove(role);
        if (this.roles.isEmpty()) {
            this.roles.add(AccountRole.USER);
        }
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public String getFullName() { return fullName; }
    public String getPhone() { return phone; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isPhoneVerified() { return phoneVerified; }
    public AccountStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Set<AccountRole> getRoles() { return Set.copyOf(roles); }
    public Instant getTermsAcceptedAt() { return termsAcceptedAt; }
    public Instant getSuspendedUntil() { return suspendedUntil; }
    public String getSuspensionReason() { return suspensionReason; }
    public boolean isEmployer() { return roles.contains(AccountRole.EMPLOYER); }
    public boolean canPublishOffers() {
        return status == AccountStatus.ACTIVE && phoneVerified && termsAcceptedAt != null
                && fullName != null && !fullName.isBlank() && phone != null && !phone.isBlank();
    }
}
