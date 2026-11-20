package co.brandon.bolsatrabajo.offers.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.contact.WhatsAppLinkBuilder;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferContactReveal;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.offers.dto.OfferContactResponse;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;
import co.brandon.bolsatrabajo.offers.persistence.OfferContactRevealRepository;

/**
 * Entrega el teléfono del autor de una oferta de servicio a una cuenta activa y verificada, con un tope de ofertas
 * distintas por ventana de 24 horas y un registro de cada consulta entregada.
 *
 * <p>El límite se comprueba y se registra sin bloquear la cuenta: dos peticiones simultáneas de la misma cuenta
 * pueden excederlo en una o dos ofertas. Se acepta porque es una barrera anti-raspado y no una cuota exacta.
 */
@Service
public class OfferContactService {
    static final Duration WINDOW = Duration.ofHours(24);

    private final JobOfferRepository offers;
    private final UserAccountRepository accounts;
    private final OfferContactRevealRepository reveals;
    private final WhatsAppLinkBuilder whatsApp;
    private final Clock clock;
    private final int dailyLimit;

    public OfferContactService(JobOfferRepository offers, UserAccountRepository accounts,
            OfferContactRevealRepository reveals, WhatsAppLinkBuilder whatsApp, Clock clock,
            @Value("${app.contact.reveal-daily-limit:30}") int dailyLimit) {
        this.offers = offers;
        this.accounts = accounts;
        this.reveals = reveals;
        this.whatsApp = whatsApp;
        this.clock = clock;
        this.dailyLimit = dailyLimit;
    }

    @Transactional
    public OfferContactResponse contact(String subject, long offerId) {
        UserAccount viewer = findAccount(subject);
        if (viewer.getStatus() != AccountStatus.ACTIVE || !viewer.isPhoneVerified()) {
            throw new ApiException(ErrorCode.VERIFIED_ACCOUNT_REQUIRED);
        }
        JobOffer offer = offers.findByIdAndStatus(offerId, OfferStatus.ACTIVE)
                .filter(found -> found.getAuthor().getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(ErrorCode.OFFER_NOT_FOUND));
        if (offer.getType() != OfferType.SERVICE) {
            throw new ApiException(ErrorCode.OFFER_CONTACT_NOT_AVAILABLE);
        }
        if (offer.getAuthor().getId().equals(viewer.getId())) {
            throw new ApiException(ErrorCode.CANNOT_CONTACT_OWN_OFFER);
        }
        Instant now = clock.instant();
        Instant since = now.minus(WINDOW);
        boolean alreadyRevealed = reveals.existsByViewer_IdAndOffer_IdAndRevealedAtAfter(viewer.getId(),
                offer.getId(), since);
        if (!alreadyRevealed && reveals.countDistinctOffersRevealedSince(viewer.getId(), since) >= dailyLimit) {
            throw new ApiException(ErrorCode.CONTACT_REVEAL_LIMIT);
        }
        reveals.save(new OfferContactReveal(offer, viewer, now));
        String phone = offer.getAuthor().getPhone();
        return new OfferContactResponse(phone, whatsApp.link(phone, offer.getTitle()));
    }

    private UserAccount findAccount(String subject) {
        try {
            return accounts.findById(Long.parseLong(subject))
                    .orElseThrow(() -> new ApiException(ErrorCode.ACCOUNT_NOT_FOUND));
        } catch (NumberFormatException exception) {
            throw new ApiException(ErrorCode.ACCOUNT_NOT_FOUND);
        }
    }
}
