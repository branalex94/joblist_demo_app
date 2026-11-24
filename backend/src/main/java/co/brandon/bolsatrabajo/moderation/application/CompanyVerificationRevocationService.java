package co.brandon.bolsatrabajo.moderation.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.auth.application.CompanyVerificationService;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerification;
import co.brandon.bolsatrabajo.auth.domain.CompanyVerificationStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.CompanyVerificationResponse;
import co.brandon.bolsatrabajo.auth.persistence.CompanyVerificationRepository;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.moderation.domain.ModerationAction;
import co.brandon.bolsatrabajo.moderation.domain.ModerationNotice;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationNoticeRepository;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.domain.OfferType;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

/**
 * Revocación de la verificación de una empresa. Todo ocurre en una transacción: la verificación pasa a {@code REVOKED},
 * la cuenta pierde el rol {@code EMPLOYER}, sus ofertas {@code JOB} activas quedan {@code INACTIVE}, y se registran la
 * acción de moderación y el aviso a la empresa. Si cualquier paso falla no queda nada cambiado.
 *
 * <p>Vive en {@code moderation} porque debe tocar verificación, cuenta, ofertas, historial y avisos, y esa es la
 * dirección de dependencia ya existente ({@code moderation} conoce {@code auth} y {@code offers}).
 */
@Service
public class CompanyVerificationRevocationService {
    static final String REVOKED_ACTION = "COMPANY_VERIFICATION_REVOKED";
    static final String INACTIVATED_ACTION = "INACTIVATED";

    private final CompanyVerificationRepository verifications;
    private final JobOfferRepository offers;
    private final ModerationActionRepository actions;
    private final ModerationNoticeRepository notices;
    private final Clock clock;

    public CompanyVerificationRevocationService(CompanyVerificationRepository verifications, JobOfferRepository offers,
            ModerationActionRepository actions, ModerationNoticeRepository notices, Clock clock) {
        this.verifications = verifications;
        this.offers = offers;
        this.actions = actions;
        this.notices = notices;
        this.clock = clock;
    }

    @Transactional
    public CompanyVerificationResponse revoke(String actor, long verificationId, String reason) {
        String normalized = reason == null ? "" : reason.trim();
        if (normalized.isEmpty()) {
            throw new ApiException(ErrorCode.REASON_REQUIRED);
        }
        // Con bloqueo de escritura: de dos revocaciones simultáneas la segunda espera y ve la verificación ya revocada.
        CompanyVerification verification = verifications.findByIdForUpdate(verificationId)
                .orElseThrow(() -> new ApiException(ErrorCode.VERIFICATION_REQUEST_NOT_FOUND));
        if (verification.getStatus() != CompanyVerificationStatus.VERIFIED) {
            throw new ApiException(ErrorCode.VERIFICATION_NOT_REVOCABLE);
        }
        Instant now = clock.instant();
        UserAccount account = verification.getAccount();
        String accountId = String.valueOf(account.getId());

        verification.revoke(actor, normalized, now);
        account.revokeRole(AccountRole.EMPLOYER, now);

        List<JobOffer> active = offers.findAllByAuthor_IdAndTypeAndStatus(account.getId(), OfferType.JOB,
                OfferStatus.ACTIVE);
        for (JobOffer offer : active) {
            if (offer.inactivate(normalized, now)) {
                actions.save(new ModerationAction(actor, "OFFER", String.valueOf(offer.getId()), INACTIVATED_ACTION,
                        normalized, now));
            }
        }
        actions.save(new ModerationAction(actor, "USER", accountId, REVOKED_ACTION, normalized, now));
        notices.save(new ModerationNotice(account, "USER", accountId, REVOKED_ACTION, normalized, now));
        return CompanyVerificationService.response(verification);
    }
}
