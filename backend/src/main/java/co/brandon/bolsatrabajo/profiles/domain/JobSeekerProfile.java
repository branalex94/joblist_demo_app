package co.brandon.bolsatrabajo.profiles.domain;

import java.time.Instant;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "job_seeker_profiles")
public class JobSeekerProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false, unique = true)
    private UserAccount account;

    @Column(nullable = false, length = 2000)
    private String skills;

    @Column(nullable = false, length = 4000)
    private String experience;

    @Column(nullable = false, length = 1200)
    private String bio;

    @Column(nullable = false)
    private boolean available;

    @Column(name = "publicly_visible", nullable = false)
    private boolean publiclyVisible;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected JobSeekerProfile() {}

    public JobSeekerProfile(UserAccount account, String skills, String experience, String bio,
            boolean available, boolean publiclyVisible, Instant now) {
        this.account = account;
        update(skills, experience, bio, available, publiclyVisible, now);
    }

    public void update(String skills, String experience, String bio, boolean available,
            boolean publiclyVisible, Instant now) {
        this.skills = skills;
        this.experience = experience;
        this.bio = bio;
        this.available = available;
        this.publiclyVisible = publiclyVisible;
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public UserAccount getAccount() { return account; }
    public String getSkills() { return skills; }
    public String getExperience() { return experience; }
    public String getBio() { return bio; }
    public boolean isAvailable() { return available; }
    public boolean isPubliclyVisible() { return publiclyVisible; }
    public Instant getUpdatedAt() { return updatedAt; }
}
