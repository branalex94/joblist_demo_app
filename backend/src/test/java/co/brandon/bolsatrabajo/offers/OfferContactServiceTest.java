package co.brandon.bolsatrabajo.offers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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
import co.brandon.bolsatrabajo.offers.application.OfferContactService;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferCategory;
import co.brandon.bolsatrabajo.offers.domain.OfferContactReveal;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.offers.dto.OfferContactResponse;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;
import co.brandon.bolsatrabajo.offers.persistence.OfferContactRevealRepository;

@ExtendWith(MockitoExtension.class)
class OfferContactServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-20T12:00:00Z");
    private static final Instant WINDOW_START = Instant.parse("2026-11-19T12:00:00Z");
    private static final int LIMIT = 3;

    @Mock private JobOfferRepository offers;
    @Mock private UserAccountRepository accounts;
    @Mock private OfferContactRevealRepository reveals;
    private OfferContactService service;
    private UserAccount viewer;
    private UserAccount author;

    @BeforeEach
    void setUp() {
        WhatsAppLinkBuilder whatsApp = new WhatsAppLinkBuilder("57", "Hola, te contacto por la oferta \"{title}\"");
        service = new OfferContactService(offers, accounts, reveals, whatsApp, Clock.fixed(NOW, ZoneOffset.UTC), LIMIT);
        viewer = account(10L, "+573001111111");
        author = account(20L, "+573002222222");
        lenientViewerLookup();
    }

    private void lenientViewerLookup() {
        org.mockito.Mockito.lenient().when(accounts.findById(10L)).thenReturn(Optional.of(viewer));
    }

    @Test
    void deliversThePhoneAndWhatsAppLinkAndRecordsTheConsultation() {
        JobOffer offer = offer(5L, OfferType.SERVICE, "Plomería a domicilio");
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE)).thenReturn(Optional.of(offer));
        when(reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(10L, 5L, WINDOW_START)).thenReturn(false);
        when(reveals.countDistinctOffersRevealedSince(10L, WINDOW_START)).thenReturn(0L);

        OfferContactResponse response = service.contact("10", 5L);

        assertThat(response.phone()).isEqualTo("+573002222222");
        assertThat(response.whatsappUrl()).startsWith("https://wa.me/573002222222?text=")
                .contains("Plomer%C3%ADa%20a%20domicilio");
        ArgumentCaptor<OfferContactReveal> saved = ArgumentCaptor.forClass(OfferContactReveal.class);
        verify(reveals).save(saved.capture());
        assertThat(saved.getValue().getViewer()).isSameAs(viewer);
        assertThat(saved.getValue().getOffer()).isSameAs(offer);
        assertThat(saved.getValue().getRevealedAt()).isEqualTo(NOW);
    }

    @Test
    void anAuthorPhoneWithoutCountryCodeGetsTheDefaultOne() {
        UserAccount national = account(20L, "3002222222");
        JobOffer offer = offer(5L, OfferType.SERVICE, "Plomería", national);
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE)).thenReturn(Optional.of(offer));

        OfferContactResponse response = service.contact("10", 5L);

        assertThat(response.phone()).isEqualTo("3002222222");
        assertThat(response.whatsappUrl()).startsWith("https://wa.me/573002222222?text=");
    }

    @Test
    void anUnverifiedViewerIsRejectedBeforeLookingAtTheOffer() {
        UserAccount unverified = new UserAccount("Luis Pérez", "+573003333333", "hash", NOW);
        ReflectionTestUtils.setField(unverified, "id", 11L);
        when(accounts.findById(11L)).thenReturn(Optional.of(unverified));

        assertThatThrownBy(() -> service.contact("11", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFIED_ACCOUNT_REQUIRED));
        verify(offers, never()).findByIdAndStatus(any(), any());
        verify(reveals, never()).save(any());
    }

    @Test
    void aSuspendedViewerIsRejected() {
        viewer.suspend(NOW);

        assertThatThrownBy(() -> service.contact("10", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.VERIFIED_ACCOUNT_REQUIRED));
        verify(reveals, never()).save(any());
    }

    @Test
    void aMissingViewerAccountIsAccountNotFound() {
        assertThatThrownBy(() -> service.contact("99", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ACCOUNT_NOT_FOUND));
        assertThatThrownBy(() -> service.contact("no-es-un-id", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.ACCOUNT_NOT_FOUND));
    }

    @Test
    void aMissingOrNotActiveOfferIsNotFound() {
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.contact("10", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_NOT_FOUND));
        verify(reveals, never()).save(any());
    }

    @Test
    void anOfferWhoseAuthorIsNotActiveIsNotFound() {
        author.suspend(NOW);
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE))
                .thenReturn(Optional.of(offer(5L, OfferType.SERVICE, "Plomería")));

        assertThatThrownBy(() -> service.contact("10", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_NOT_FOUND));
        verify(reveals, never()).save(any());
    }

    @Test
    void aJobOfferHasNoDirectContact() {
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE))
                .thenReturn(Optional.of(offer(5L, OfferType.JOB, "Auxiliar de bodega")));

        assertThatThrownBy(() -> service.contact("10", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.OFFER_CONTACT_NOT_AVAILABLE));
        verify(reveals, never()).save(any());
    }

    @Test
    void theAuthorCannotConsultTheirOwnOfferAndNothingIsRecorded() {
        when(accounts.findById(20L)).thenReturn(Optional.of(author));
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE))
                .thenReturn(Optional.of(offer(5L, OfferType.SERVICE, "Plomería")));

        assertThatThrownBy(() -> service.contact("20", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.CANNOT_CONTACT_OWN_OFFER));
        verify(reveals, never()).save(any());
        verify(reveals, never()).countDistinctOffersRevealedSince(any(), any());
    }

    @Test
    void aNewOfferIsRejectedOnceTheLimitIsReached() {
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE))
                .thenReturn(Optional.of(offer(5L, OfferType.SERVICE, "Plomería")));
        when(reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(10L, 5L, WINDOW_START)).thenReturn(false);
        when(reveals.countDistinctOffersRevealedSince(10L, WINDOW_START)).thenReturn((long) LIMIT);

        assertThatThrownBy(() -> service.contact("10", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.CONTACT_REVEAL_LIMIT));
        verify(reveals, never()).save(any());
    }

    @Test
    void justBelowTheLimitStillDelivers() {
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE))
                .thenReturn(Optional.of(offer(5L, OfferType.SERVICE, "Plomería")));
        when(reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(10L, 5L, WINDOW_START)).thenReturn(false);
        when(reveals.countDistinctOffersRevealedSince(10L, WINDOW_START)).thenReturn((long) LIMIT - 1);

        assertThat(service.contact("10", 5L).phone()).isEqualTo("+573002222222");
        verify(reveals).save(any(OfferContactReveal.class));
    }

    @Test
    void anOfferAlreadyRevealedInTheWindowIsDeliveredEvenAtTheLimit() {
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE))
                .thenReturn(Optional.of(offer(5L, OfferType.SERVICE, "Plomería")));
        when(reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(10L, 5L, WINDOW_START)).thenReturn(true);

        assertThat(service.contact("10", 5L).phone()).isEqualTo("+573002222222");
        verify(reveals, never()).countDistinctOffersRevealedSince(any(), any());
        verify(reveals).save(any(OfferContactReveal.class));
    }

    @Test
    void theLimitComesFromTheConfiguredValue() {
        WhatsAppLinkBuilder whatsApp = new WhatsAppLinkBuilder("57", "Hola \"{title}\"");
        OfferContactService strict = new OfferContactService(offers, accounts, reveals, whatsApp,
                Clock.fixed(NOW, ZoneOffset.UTC), 1);
        when(offers.findByIdAndStatus(5L, OfferStatus.ACTIVE))
                .thenReturn(Optional.of(offer(5L, OfferType.SERVICE, "Plomería")));
        when(reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(10L, 5L, WINDOW_START)).thenReturn(false);
        when(reveals.countDistinctOffersRevealedSince(10L, WINDOW_START)).thenReturn(1L);

        assertThatThrownBy(() -> strict.contact("10", 5L))
                .satisfies(ApiErrorAssertions.code(ErrorCode.CONTACT_REVEAL_LIMIT));
    }

    private JobOffer offer(long id, OfferType type, String title) {
        return offer(id, type, title, author);
    }

    private static JobOffer offer(long id, OfferType type, String title, UserAccount offerAuthor) {
        OfferCategory category = new OfferCategory("Servicios", NOW);
        ReflectionTestUtils.setField(category, "id", 7L);
        JobOffer offer = new JobOffer(offerAuthor, category, type, title, "Descripción", "Servicios", "Puerto Asís",
                null, null, null, NOW);
        ReflectionTestUtils.setField(offer, "id", id);
        offer.activate(NOW);
        return offer;
    }

    private static UserAccount account(long id, String phone) {
        UserAccount account = new UserAccount("Ana Torres", phone, "hash", NOW);
        ReflectionTestUtils.setField(account, "id", id);
        account.verifyPhone(NOW);
        return account;
    }
}
