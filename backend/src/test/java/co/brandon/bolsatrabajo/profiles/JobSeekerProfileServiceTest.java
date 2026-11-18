package co.brandon.bolsatrabajo.profiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.profiles.application.JobSeekerProfileService;
import co.brandon.bolsatrabajo.profiles.domain.JobSeekerProfile;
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
                "Ventas, servicio al cliente", "Dos años en comercio", "Responsable y puntual", false, true));

        assertThat(result.available()).isFalse();
        assertThat(result.publiclyVisible()).isTrue();
        verify(profiles).save(any(JobSeekerProfile.class));
    }

    @Test
    void searchWithoutTextAsksTheRepositoryWithAnEmptyStringNeverNull() {
        var pageable = PageRequest.of(0, 10);
        when(profiles.searchAvailable("", pageable)).thenReturn(new PageImpl<>(List.of(), pageable, 0));

        service.search(null, pageable);
        service.search("", pageable);
        service.search("   ", pageable);

        verify(profiles, times(3)).searchAvailable("", pageable);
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
        JobSeekerProfile profile = new JobSeekerProfile(account, "Ventas", "Dos años", "Puntual", true, true, NOW);
        var pageable = PageRequest.of(0, 10);
        when(profiles.searchAvailable("ventas", pageable)).thenReturn(new PageImpl<>(List.of(profile), pageable, 1));

        var result = service.search(" ventas ", pageable);

        assertThat(result.getTotalElements()).isEqualTo(1);
        assertThat(result.getContent().get(0).fullName()).isEqualTo("Ana T.");
        assertThat(Arrays.stream(PublicJobSeekerProfileResponse.class.getRecordComponents())
                .map(component -> component.getName()).toList())
                .doesNotContain("phone", "address", "document", "accountId");
    }
}
