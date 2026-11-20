package co.brandon.bolsatrabajo.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.common.error.ApiErrorController;
import co.brandon.bolsatrabajo.common.error.ApiErrorFactory;
import co.brandon.bolsatrabajo.common.error.GlobalExceptionHandler;
import co.brandon.bolsatrabajo.offers.api.OfferController;
import co.brandon.bolsatrabajo.offers.application.OfferContactService;
import co.brandon.bolsatrabajo.offers.application.OfferService;
import co.brandon.bolsatrabajo.offers.dto.PublicOfferResponse;
import co.brandon.bolsatrabajo.profiles.api.JobSeekerProfileController;
import co.brandon.bolsatrabajo.profiles.application.JobSeekerProfileService;
import co.brandon.bolsatrabajo.profiles.domain.ExperienceRange;
import co.brandon.bolsatrabajo.profiles.domain.SkillType;
import co.brandon.bolsatrabajo.profiles.dto.PublicJobSeekerProfileResponse;
import co.brandon.bolsatrabajo.security.ClockConfig;
import co.brandon.bolsatrabajo.security.JwtAuthFilter;
import co.brandon.bolsatrabajo.security.JwtService;
import co.brandon.bolsatrabajo.security.LocalRsaKeyConfig;
import co.brandon.bolsatrabajo.security.PrivilegedSessionProperties;
import co.brandon.bolsatrabajo.security.SecurityErrorWriter;
import co.brandon.bolsatrabajo.security.WebSecurityConfig;

/** Contrato de entradas inválidas en los listados paginados: 400 con code estable, nunca 500. */
@WebMvcTest({OfferController.class, JobSeekerProfileController.class})
@Import({WebMvcContractConfig.class, WebSecurityConfig.class, JwtAuthFilter.class, SecurityErrorWriter.class,
        ApiErrorFactory.class, ApiErrorController.class, GlobalExceptionHandler.class, JwtService.class, PrivilegedSessionProperties.class,
        ClockConfig.class, LocalRsaKeyConfig.class})
@ActiveProfiles("local")
class PaginationContractTest {
    @MockitoBean private OfferService offers;
    @MockitoBean private OfferContactService offerContacts;
    @MockitoBean private JobSeekerProfileService profiles;
    @MockitoBean private UserAccountRepository accounts;
    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;

    @BeforeEach
    void stubs() {
        UserAccount account = Mockito.mock(UserAccount.class);
        when(account.getStatus()).thenReturn(AccountStatus.ACTIVE);
        when(accounts.findById(7L)).thenReturn(Optional.of(account));
        Page<PublicOfferResponse> noOffers = new PageImpl<>(List.of());
        when(offers.searchPublic(any(), any(), any(), any(), any())).thenReturn(noOffers);
        Page<PublicJobSeekerProfileResponse> noProfiles = new PageImpl<>(List.of());
        when(profiles.search(any(), any(), any(), any())).thenReturn(noProfiles);
    }

    private String bearer() {
        return "Bearer " + jwtService.createAccessToken("7", List.of("USER"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"page=-1", "page=abc", "size=0", "size=-5", "size=abc", "page=1.5"})
    void invalidPaginationParametersAreRejectedWith400(String query) throws Exception {
        String parameter = query.substring(0, query.indexOf('='));

        mockMvc.perform(get("/api/offers?" + query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.path").value("/api/offers"))
                .andExpect(jsonPath("$.details[0].field").value(parameter));
    }

    @Test
    void invalidPaginationIsAlsoRejectedOnProfiles() throws Exception {
        mockMvc.perform(get("/api/profiles?page=-1").header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.details[0].field").value("page"));
    }

    @Test
    void validPaginationReachesTheService() throws Exception {
        mockMvc.perform(get("/api/offers?page=2&size=10&sort=title,desc")).andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(offers).searchPublic(any(), any(), any(), any(), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(10);
        assertThat(pageable.getValue().getSort().getOrderFor("title")).isNotNull();
    }

    @Test
    void sizeAboveTheMaximumIsClampedTo100() throws Exception {
        mockMvc.perform(get("/api/offers?size=500")).andExpect(status().isOk());

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(offers).searchPublic(any(), any(), any(), any(), pageable.capture());
        assertThat(pageable.getValue().getPageSize()).isEqualTo(100);
    }

    @Test
    void unknownSortOnOffersIs400NotAServerError() throws Exception {
        mockMvc.perform(get("/api/offers?sort=zzz"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.details[0].field").value("sort"))
                .andExpect(jsonPath("$.details[0].code").value("UNKNOWN_PROPERTY"));
    }

    @Test
    void internalOfferColumnsCannotBeSortedOn() throws Exception {
        mockMvc.perform(get("/api/offers?sort=author.passwordHash"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void unknownSortOnProfilesIs400() throws Exception {
        mockMvc.perform(get("/api/profiles?sort=zzz").header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.details[0].field").value("sort"));
    }

    @Test
    void profileFiltersReachTheServiceAsLists() throws Exception {
        mockMvc.perform(get("/api/profiles?experienceRanges=THREE_TO_FIVE,OVER_FIVE&skillTypes=BEAUTY&skillTypes=SECURITY")
                .header("Authorization", bearer())).andExpect(status().isOk());

        verify(profiles).search(isNull(), eq(List.of(ExperienceRange.THREE_TO_FIVE, ExperienceRange.OVER_FIVE)),
                eq(List.of(SkillType.BEAUTY, SkillType.SECURITY)), any());
    }

    @Test
    void unknownProfileFilterValuesAre400NamingTheParameter() throws Exception {
        mockMvc.perform(get("/api/profiles?skillTypes=NINGUNO").header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.details[0].field").value("skillTypes"));
        mockMvc.perform(get("/api/profiles?experienceRanges=MUCHOS").header("Authorization", bearer()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.details[0].field").value("experienceRanges"));
    }

    @Test
    void allowedSortOnProfilesIs200() throws Exception {
        mockMvc.perform(get("/api/profiles?sort=updatedAt,desc").header("Authorization", bearer()))
                .andExpect(status().isOk());
        verify(profiles).search(isNull(), isNull(), isNull(), any());
    }

    @Test
    void invalidEnumFilterIs400() throws Exception {
        mockMvc.perform(get("/api/offers?type=NOPE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.details[0].field").value("type"));
    }
}
