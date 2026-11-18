package co.brandon.bolsatrabajo.profiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.profiles.application.JobSeekerProfileService;
import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.JobSeekerProfile;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;
import co.brandon.bolsatrabajo.profiles.dto.PublicJobSeekerProfileResponse;
import co.brandon.bolsatrabajo.profiles.dto.SaveJobSeekerProfileRequest;
import co.brandon.bolsatrabajo.profiles.persistence.JobSeekerProfileRepository;

@ExtendWith(MockitoExtension.class)
class JobSeekerProfileServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    @Mock private JobSeekerProfileRepository profiles;
    @Mock private UserAccountRepository accounts;
    private JobSeekerProfileService service;

    @BeforeEach
    void setUp() { service = new JobSeekerProfileService(profiles, accounts, Clock.fixed(NOW, ZoneOffset.UTC)); }

    @Test
    void ownerCanSaveAndDeactivateAvailability() {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        ReflectionTestUtils.setField(account, "id", 42L);
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        when(profiles.findByAccount_Id(42L)).thenReturn(Optional.empty());
        when(profiles.save(any(JobSeekerProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.save("42", new SaveJobSeekerProfileRequest(
                "Ventas, servicio al cliente", "Dos años en comercio", "Responsable y puntual", false, true,
                null, Set.of(SkillType.CUSTOMER_SERVICE_SALES)));

        assertThat(result.available()).isFalse();
        assertThat(result.publiclyVisible()).isTrue();
        verify(profiles).save(any(JobSeekerProfile.class));
    }

    @Test
    void savingReplacesTheLabelsOfAnExistingProfile() {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        ReflectionTestUtils.setField(account, "id", 42L);
        JobSeekerProfile existing = new JobSeekerProfile(account, "Ventas", "Dos años", "Puntual", true, true,
                ExperienceRange.UNDER_1, Set.of(SkillType.CONSTRUCTION, SkillType.SECURITY), NOW);
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        when(profiles.findByAccount_Id(42L)).thenReturn(Optional.of(existing));
        when(profiles.save(any(JobSeekerProfile.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.save("42", new SaveJobSeekerProfileRequest(
                "  Ventas  ", "Dos años", "Puntual", true, true, null, Set.of(SkillType.BEAUTY)));

        assertThat(result.skillTypes()).containsExactly(SkillType.BEAUTY);
        assertThat(result.experienceRange()).isNull();
        assertThat(result.fullName()).isEqualTo("Ana Torres");
        assertThat(result.skills()).isEqualTo("Ventas");
    }

    @Test
    void aLegacyProfileWithoutLabelsIsReturnedWithNullAndEmptyAndNoLabelIsAssigned() {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        ReflectionTestUtils.setField(account, "id", 42L);
        JobSeekerProfile legacy = new JobSeekerProfile(account, "Ventas", "Dos años", "Puntual", true, true,
                null, null, NOW);
        when(accounts.findById(42L)).thenReturn(Optional.of(account));
        when(profiles.findByAccount_Id(42L)).thenReturn(Optional.of(legacy));

        var result = service.ownProfile("42");

        assertThat(result.experienceRange()).isNull();
        assertThat(result.skillTypes()).isEmpty();
    }

    @Test
    void searchWithoutTextAsksTheRepositoryWithAnEmptyStringNeverNull() {
        var pageable = PageRequest.of(0, 10);
        when(profiles.searchAvailable(eq(""), eq(false), anyCollection(), eq(false), anyCollection(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.search(null, null, null, pageable);
        service.search("", null, null, pageable);
        service.search("   ", List.of(), List.of(), pageable);

        verify(profiles, times(3)).searchAvailable(eq(""), eq(false), anyCollection(), eq(false), anyCollection(),
                eq(pageable));
    }

    @Test
    void absentAndEmptyFiltersNeverReachTheRepositoryAsNullOrEmptyLists() {
        var pageable = PageRequest.of(0, 10);
        when(profiles.searchAvailable(any(), anyBoolean(), any(), anyBoolean(), any(), any()))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.search(null, null, List.of(), pageable);

        ArgumentCaptor<Collection<ExperienceRange>> ranges = ArgumentCaptor.forClass(Collection.class);
        ArgumentCaptor<Collection<SkillType>> skills = ArgumentCaptor.forClass(Collection.class);
        verify(profiles).searchAvailable(eq(""), eq(false), ranges.capture(), eq(false), skills.capture(), eq(pageable));
        assertThat(ranges.getValue()).isNotEmpty();
        assertThat(skills.getValue()).isNotEmpty();
    }

    @Test
    void presentFiltersAreActiveAndKeepTheirValues() {
        var pageable = PageRequest.of(0, 10);
        var ranges = List.of(ExperienceRange.THREE_TO_FIVE, ExperienceRange.OVER_FIVE);
        var skills = List.of(SkillType.FOOD_KITCHEN);
        when(profiles.searchAvailable("ventas", true, ranges, true, skills, pageable))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.search(" ventas ", ranges, skills, pageable);

        verify(profiles).searchAvailable("ventas", true, ranges, true, skills, pageable);
    }

    @Test
    void onlyOneFilterActiveLeavesTheOtherInactive() {
        var pageable = PageRequest.of(0, 10);
        var skills = List.of(SkillType.BEAUTY, SkillType.SECURITY);
        when(profiles.searchAvailable(eq(""), eq(false), anyCollection(), eq(true), eq(skills), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.search(null, null, skills, pageable);

        verify(profiles).searchAvailable(eq(""), eq(false), anyCollection(), eq(true), eq(skills), eq(pageable));
    }

    @Test
    void displayNameKeepsTheFirstNameAndTheInitialOfTheSecondWord() {
        assertThat(JobSeekerProfileService.displayName("Carlos Martínez Rojas")).isEqualTo("Carlos M.");
        assertThat(JobSeekerProfileService.displayName("Juan Carlos Pérez")).isEqualTo("Juan C.");
        assertThat(JobSeekerProfileService.displayName("  ana    torres  ")).isEqualTo("ana T.");
        assertThat(JobSeekerProfileService.displayName("Álvaro Ñúñez")).isEqualTo("Álvaro Ñ.");
        assertThat(JobSeekerProfileService.displayName("Carlos")).isEqualTo("Carlos");
        assertThat(JobSeekerProfileService.displayName("   ")).isEmpty();
        assertThat(JobSeekerProfileService.displayName(null)).isEmpty();
    }

    @Test
    void searchReturnsOnlyTheExplicitlyPublicProfileFields() {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "hash", NOW);
        JobSeekerProfile profile = new JobSeekerProfile(account, "Ventas", "Dos años", "Puntual", true, true,
                ExperienceRange.OVER_FIVE, Set.of(SkillType.CONSTRUCTION, SkillType.BEAUTY), NOW);
        var pageable = PageRequest.of(0, 10);
        when(profiles.searchAvailable(eq("ventas"), eq(false), anyCollection(), eq(false), anyCollection(), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(profile), pageable, 1));

        var result = service.search(" ventas ", null, null, pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).fullName()).isEqualTo("Ana T.");
        assertThat(result.getContent().get(0).experienceRange()).isEqualTo(ExperienceRange.OVER_FIVE);
        assertThat(result.getContent().get(0).skillTypes()).containsExactly(SkillType.CONSTRUCTION, SkillType.BEAUTY);
        assertThat(Arrays.stream(PublicJobSeekerProfileResponse.class.getRecordComponents())
                .map(component -> component.getName()).toList())
                .doesNotContain("phone", "address", "document", "accountId");
    }
}
