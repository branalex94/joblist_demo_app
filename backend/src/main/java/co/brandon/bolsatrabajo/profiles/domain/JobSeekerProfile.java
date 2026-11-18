package co.brandon.bolsatrabajo.profiles.domain;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import org.hibernate.annotations.BatchSize;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

    @Enumerated(EnumType.STRING)
    @Column(name = "experience_range", length = 16)
    private ExperienceRange experienceRange;

    @ElementCollection
    @CollectionTable(name = "job_seeker_profile_skill_types", joinColumns = @JoinColumn(name = "profile_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "skill_type", nullable = false, length = 32)
    @BatchSize(size = 50)
    private Set<SkillType> skillTypes = new HashSet<>();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected JobSeekerProfile() {}

    public JobSeekerProfile(UserAccount account, String skills, String experience, String bio,
            boolean available, boolean publiclyVisible, ExperienceRange experienceRange, Set<SkillType> skillTypes,
            Instant now) {
        this.account = account;
        update(skills, experience, bio, available, publiclyVisible, experienceRange, skillTypes, now);
    }

    public void update(String skills, String experience, String bio, boolean available,
            boolean publiclyVisible, ExperienceRange experienceRange, Set<SkillType> skillTypes, Instant now) {
        this.skills = skills;
        this.experience = experience;
        this.bio = bio;
        this.available = available;
        this.publiclyVisible = publiclyVisible;
        this.experienceRange = experienceRange;
        // Se reemplazan las etiquetas en la misma colección gestionada; null equivale a vaciarlas.
        Set<SkillType> replacement = skillTypes == null ? Set.of() : new HashSet<>(skillTypes);
        this.skillTypes.clear();
        this.skillTypes.addAll(replacement);
        this.updatedAt = now;
    }

    public Long getId() { return id; }
    public UserAccount getAccount() { return account; }
    public String getSkills() { return skills; }
    public String getExperience() { return experience; }
    public String getBio() { return bio; }
    public boolean isAvailable() { return available; }
    public boolean isPubliclyVisible() { return publiclyVisible; }
    public ExperienceRange getExperienceRange() { return experienceRange; }
    public Set<SkillType> getSkillTypes() { return skillTypes; }
    public Instant getUpdatedAt() { return updatedAt; }
}
