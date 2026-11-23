package co.brandon.bolsatrabajo.moderation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.common.error.ApiErrorAssertions;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.contact.WhatsAppLinkBuilder;
import co.brandon.bolsatrabajo.moderation.application.ReportContactService;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationReport;
import co.brandon.bolsatrabajo.moderation.domain.ReportCategory;
import co.brandon.bolsatrabajo.moderation.domain.ReportTargetType;
import co.brandon.bolsatrabajo.moderation.dto.ReportContactResponse;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationReportRepository;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@ExtendWith(MockitoExtension.class)
class ReportContactServiceTest {
    private static final Instant NOW = Instant.parse("2026-10-20T12:00:00Z");
    @Mock private ModerationReportRepository reports;
    @Mock private JobOfferRepository offers;
    @Mock private UserAccountRepository accounts;
    @Mock private ModerationActionRepository actions;
    private ReportContactService service;

    @BeforeEach
    void setUp() {
        service = new ReportContactService(reports, offers, accounts, actions,
                new WhatsAppLinkBuilder("57", "Hola \"{title}\""), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void anOfferReportOpensTheAuthorContactAndRecordsWhoOpenedItAndFromWhichReport() {
        UserAccount author = account(8L, "Dev Empresa", "+573001112233");
        JobOffer offer = mock(JobOffer.class);
        when(offer.getAuthor()).thenReturn(author);
        when(offer.getId()).thenReturn(27L);
        when(offer.getTitle()).thenReturn("Limpieza de hogares");
        when(reports.findById(5L)).thenReturn(Optional.of(report(5L, ReportTargetType.OFFER, 27L)));
        when(offers.findById(27L)).thenReturn(Optional.of(offer));

        ReportContactResponse contact = service.contact("42", 5L);

        assertThat(contact.accountId()).isEqualTo(8L);
        assertThat(contact.accountName()).isEqualTo("Dev Empresa");
        assertThat(contact.phone()).isEqualTo("+573001112233");
        assertThat(contact.whatsappUrl()).startsWith("https://wa.me/573001112233?text=")
                .contains("Limpieza%20de%20hogares");
        ArgumentCaptor<ModerationAction> saved = ArgumentCaptor.forClass(ModerationAction.class);
        verify(actions).save(saved.capture());
        ModerationAction action = saved.getValue();
        assertThat(action.getActorId()).isEqualTo("42");
        assertThat(action.getTargetType()).isEqualTo("USER");
        assertThat(action.getTargetId()).isEqualTo("8");
        assertThat(action.getAction()).isEqualTo("CONTACT_OPENED");
        assertThat(action.getReason()).isEqualTo("Reporte #5 sobre la oferta #27");
        assertThat(action.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void aUserReportOpensTheReportedAccountAndEveryOpeningIsRecorded() {
        UserAccount reported = account(7L, "Dev Completo", "3001234567");
        when(reports.findById(6L)).thenReturn(Optional.of(report(6L, ReportTargetType.USER, 7L)));
        when(accounts.findById(7L)).thenReturn(Optional.of(reported));

        service.contact("42", 6L);
        ReportContactResponse second = service.contact("42", 6L);

        assertThat(second.accountId()).isEqualTo(7L);
        assertThat(second.whatsappUrl()).startsWith("https://wa.me/573001234567?text=");
        verify(actions, times(2)).save(any(ModerationAction.class));
    }

    @Test
    void aMissingReportOrTargetFailsWithItsCodeAndRecordsNothing() {
        when(reports.findById(1L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.contact("42", 1L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORT_NOT_FOUND));

        when(reports.findById(2L)).thenReturn(Optional.of(report(2L, ReportTargetType.OFFER, 99L)));
        when(offers.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.contact("42", 2L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORTED_OFFER_NOT_FOUND));

        when(reports.findById(3L)).thenReturn(Optional.of(report(3L, ReportTargetType.USER, 98L)));
        when(accounts.findById(98L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.contact("42", 3L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.REPORTED_USER_NOT_FOUND));
        verify(actions, never()).save(any());
    }

    private static ModerationReport report(long id, ReportTargetType type, long targetId) {
        ModerationReport report = new ModerationReport(account(1L, "Reportante", "+573000000001"), type, targetId,
                type == ReportTargetType.OFFER ? ReportCategory.SCAM : ReportCategory.HARASSMENT, null, NOW);
        ReflectionTestUtils.setField(report, "id", id);
        return report;
    }

    private static UserAccount account(long id, String name, String phone) {
        UserAccount account = new UserAccount(name, phone, "hash", NOW);
        ReflectionTestUtils.setField(account, "id", id);
        return account;
    }
}
