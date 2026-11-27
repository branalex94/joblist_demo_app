package co.brandon.bolsatrabajo.moderation.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import co.brandon.bolsatrabajo.common.error.ApiException;
import co.brandon.bolsatrabajo.common.error.ErrorCode;
import co.brandon.bolsatrabajo.applications.application.ApplicationClosureService;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.moderation.domain.*;
import co.brandon.bolsatrabajo.moderation.dto.*;
import co.brandon.bolsatrabajo.moderation.persistence.*;
import co.brandon.bolsatrabajo.offers.application.OfferService;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
import co.brandon.bolsatrabajo.offers.dto.OfferResponse;
import co.brandon.bolsatrabajo.offers.domain.OfferStatus;
import co.brandon.bolsatrabajo.offers.persistence.JobOfferRepository;

@Service
public class ModerationService {
    private final UserAccountRepository accounts;
    private final JobOfferRepository offers;
    private final ModerationReportRepository reports;
    private final ModerationAppealRepository appeals;
    private final ModerationActionRepository actions;
    private final ModerationNoticeRepository notices;
    private final RefreshTokenRepository sessions;
    private final ApplicationClosureService applicationClosure;
    private final ReportTargetSummaries targets;
    private final OfferReportsCascade reportsCascade;
    private final AccountAdministrationService accountView;
    private final Clock clock;
    public ModerationService(UserAccountRepository accounts, JobOfferRepository offers, ModerationReportRepository reports,
            ModerationAppealRepository appeals, ModerationActionRepository actions, ModerationNoticeRepository notices,
            RefreshTokenRepository sessions, ApplicationClosureService applicationClosure, ReportTargetSummaries targets,
            OfferReportsCascade reportsCascade, AccountAdministrationService accountView, Clock clock) {
        this.accounts=accounts; this.offers=offers; this.reports=reports; this.appeals=appeals; this.actions=actions;
        this.notices=notices; this.sessions=sessions; this.applicationClosure=applicationClosure; this.targets=targets; this.reportsCascade=reportsCascade; this.accountView=accountView; this.clock=clock;
    }

    @Transactional
    public OfferResponse moderateOffer(String actor, long offerId, String action, String reason) {
        String normalized=requiredReason(reason); JobOffer offer=offers.findById(offerId).orElseThrow(() -> new ApiException(ErrorCode.OFFER_NOT_FOUND)); Instant now=clock.instant();
        try { offer.moderate(action, normalized, now); } catch (IllegalStateException ex) { throw new ApiException(ErrorCode.OFFER_STATE_INVALID); }
        // Cerrar una oferta cierra también sus postulaciones abiertas, en la misma transacción.
        if ("CLOSE".equals(action)) applicationClosure.closeOpenApplications(offerId);
        audit(actor,"OFFER",String.valueOf(offerId),action,normalized,now); notice(offer.getAuthor(),"OFFER",String.valueOf(offerId),action,normalized,now);
        // Una decisión sobre la oferta resuelve también sus reportes abiertos, sea cual sea la vía por la que llegó.
        reportsCascade.apply(actor,offerId,action,normalized,now);
        return OfferService.response(offer);
    }

    @Transactional
    public AccountManagementResponse suspendAccount(String actor,long accountId,Instant until,String reason) {
        String normalized=requiredReason(reason); UserAccount account=findAccount(accountId); Instant now=clock.instant();
        if (until != null && !until.isAfter(now)) throw new ApiException(ErrorCode.SUSPENSION_END_INVALID);
        protectAdministrator(actor,account);
        account.suspend(now,until,normalized); sessions.revokeAllBySubject(String.valueOf(accountId));
        actions.save(new ModerationAction(actor,"USER",String.valueOf(accountId),"SUSPENDED",normalized,now,until));
        notice(account,"USER",String.valueOf(accountId),"SUSPENDED",normalized,now);
        return accountView.response(account);
    }

    @Transactional
    public AccountManagementResponse restoreAccount(String actor,long accountId,String reason) {
        String normalized=requiredReason(reason); UserAccount account=findAccount(accountId); Instant now=clock.instant(); account.setStatus(AccountStatus.ACTIVE,now);
        audit(actor,"USER",String.valueOf(accountId),"RESTORED",normalized,now); notice(account,"USER",String.valueOf(accountId),"RESTORED",normalized,now);
        return accountView.response(account);
    }

    /**
     * Advierte a una cuenta: deja la acción `WARN` en el historial y avisa a la persona con el motivo, en una sola
     * transacción. No cambia el estado de la cuenta ni cierra sus sesiones. Las advertencias de una cuenta son estas
     * acciones del historial: no hay otra fuente.
     */
    @Transactional
    public ModerationActionResponse warnAccount(String actor,long accountId,String reason) {
        String normalized=requiredReason(reason); UserAccount account=findAccount(accountId); Instant now=clock.instant();
        protectAdministratorFromWarning(actor,account);
        ModerationAction saved=actions.save(new ModerationAction(actor,"USER",String.valueOf(accountId),"WARN",normalized,now));
        notice(account,"USER",String.valueOf(accountId),"WARN",normalized,now);
        return ModerationActionResponse.of(saved);
    }

    /**
     * Solo un administrador advierte a otro. A diferencia de la suspensión, advertir no quita acceso, así que no hay
     * regla de «última cuenta administradora activa» ni bloqueos de escritura. El rol del actor se lee de la base de datos.
     */
    private void protectAdministratorFromWarning(String actor,UserAccount target) {
        if (target.getRoles().contains(AccountRole.ADMIN) && !isAdministrator(actor)) throw new ApiException(ErrorCode.ADMIN_WARNING_FORBIDDEN);
    }

    /**
     * Resuelve o descarta un reporte y, si se pide, aplica en el mismo paso una acción sobre su objetivo con el mismo
     * motivo. Todo ocurre en una transacción: si la acción falla (estado de la oferta, protección de administradores,
     * fecha pasada, objetivo inexistente) el reporte sigue abierto y no se registra ni avisa nada.
     */
    @Transactional
    public ReportManagementResponse resolveReport(String actor,long reportId,String decision,String reason,ReportAction action,Instant suspendedUntil) {
        String normalized=requiredReason(reason); ReportStatus status=switch(decision){case "RESOLVE"->ReportStatus.RESOLVED;case "DISMISS"->ReportStatus.DISMISSED;default->throw new ApiException(ErrorCode.REPORT_DECISION_INVALID);};
        ModerationReport report=reports.findById(reportId).orElseThrow(() -> new ApiException(ErrorCode.REPORT_NOT_FOUND));
        requireCompatibleAction(report,status,action,suspendedUntil);
        try { report.resolve(status,actor,normalized,clock.instant()); } catch(IllegalStateException ex){throw new ApiException(ErrorCode.REPORT_NOT_OPEN);}
        if (action != null) applyAction(actor,report,action,normalized,suspendedUntil);
        audit(actor,"REPORT",String.valueOf(reportId),decision,normalized,clock.instant());
        // Notify only the reporter. This communicates resolution without exposing reporter identity to the target.
        notice(report.getReporter(),"REPORT",String.valueOf(reportId),decision,normalized,clock.instant());
        return reportResponse(report,targets.forReport(report));
    }

    private static void requireCompatibleAction(ModerationReport report,ReportStatus status,ReportAction action,Instant suspendedUntil) {
        boolean valid = action == null
                ? suspendedUntil == null
                : status == ReportStatus.RESOLVED && action.appliesTo(report.getTargetType())
                        && (action == ReportAction.SUSPEND || suspendedUntil == null);
        if (!valid) throw new ApiException(ErrorCode.REPORT_ACTION_NOT_ALLOWED);
    }

    private void applyAction(String actor,ModerationReport report,ReportAction action,String reason,Instant suspendedUntil) {
        if (action == ReportAction.SUSPEND) suspendAccount(actor,report.getTargetId(),suspendedUntil,reason);
        else moderateOffer(actor,report.getTargetId(),action.name(),reason);
    }

    @Transactional
    public ModerationAppealResponse submitAppeal(String subject,AppealRequest request) {
        UserAccount account=findSubject(subject); String type=request.targetType().trim().toUpperCase(); String id=String.valueOf(request.targetId());
        boolean allowed;
        if ("USER".equals(type)) allowed=String.valueOf(account.getId()).equals(id) && account.getStatus()==AccountStatus.SUSPENDED;
        else if ("OFFER".equals(type)) { JobOffer offer=offers.findById(request.targetId()).orElseThrow(()->new ApiException(ErrorCode.OFFER_NOT_FOUND)); allowed=offer.getAuthor().getId().equals(account.getId()) && (offer.getStatus()==OfferStatus.REJECTED || offer.getStatus()==OfferStatus.HIDDEN); }
        else throw new ApiException(ErrorCode.APPEAL_TARGET_INVALID);
        if(!allowed) throw new ApiException(ErrorCode.APPEAL_NOT_ALLOWED);
        if(appeals.existsByAppellant_IdAndTargetTypeAndTargetIdAndStatus(account.getId(),type,id,"OPEN")) throw new ApiException(ErrorCode.APPEAL_ALREADY_OPEN);
        ModerationAppeal saved=appeals.save(new ModerationAppeal(account,type,id,request.explanation().trim(),clock.instant()));
        audit(subject,type,id,"APPEAL_SUBMITTED",request.explanation().trim(),clock.instant()); return appealResponse(saved);
    }

    @Transactional(readOnly=true)
    public Page<ModerationAppealResponse> appealQueue(Pageable pageable){return appeals.findAllByStatus("OPEN",pageable).map(ModerationService::appealResponse);}

    @Transactional(readOnly=true)
    public Page<ModerationActionResponse> actionHistory(Pageable pageable){return actions.findAll(pageable).map(ModerationActionResponse::of);}

    @Transactional(readOnly=true)
    public Page<ReportManagementResponse> reportQueue(Pageable pageable){Page<ModerationReport> page=reports.findAllByStatus(ReportStatus.OPEN,pageable); var summaries=targets.forReports(page.getContent()); return page.map(r->reportResponse(r,summaries.get(r.getId())));}

    @Transactional
    public ModerationAppealResponse resolveAppeal(String actor,long appealId,String decision,String reason) {
        String normalized=requiredReason(reason); ModerationAppeal appeal=appeals.findById(appealId).orElseThrow(()->new ApiException(ErrorCode.APPEAL_NOT_FOUND));
        String result=switch(decision){case "ACCEPT"->"ACCEPTED";case "REJECT"->"REJECTED";default->throw new ApiException(ErrorCode.APPEAL_DECISION_INVALID);};
        try{appeal.resolve(result,actor,normalized,clock.instant());}catch(IllegalStateException ex){throw new ApiException(ErrorCode.APPEAL_NOT_OPEN);}
        Instant now=clock.instant();
        if("ACCEPTED".equals(result)) {
            if("USER".equals(appeal.getTargetType())) { UserAccount account=findAccount(Long.parseLong(appeal.getTargetId())); account.setStatus(AccountStatus.ACTIVE,now); }
            else offers.findById(Long.parseLong(appeal.getTargetId())).ifPresent(offer->{ try{offer.moderate("RESTORE",normalized,now);}catch(IllegalStateException ignored){ } });
        }
        audit(actor,"APPEAL",String.valueOf(appealId),result,normalized,now); notice(appeal.getAppellant(),appeal.getTargetType(),appeal.getTargetId(),"APPEAL_"+result,normalized,now);
        return appealResponse(appeal);
    }

    @Transactional(readOnly=true)
    public Page<ModerationNoticeResponse> notices(String subject,Pageable pageable){UserAccount account=findSubject(subject); return notices.findAllByRecipient_Id(account.getId(),pageable).map(ModerationService::noticeResponse);}

    @Transactional(readOnly=true)
    public UnreadNoticesResponse unreadNoticeCount(String subject){return new UnreadNoticesResponse(notices.countByRecipient_IdAndReadAtIsNull(findSubject(subject).getId()));}

    /** Marca un aviso propio como leído; un aviso ajeno y uno inexistente dan el mismo error. Repetirlo conserva la fecha. */
    @Transactional
    public ModerationNoticeResponse markNoticeRead(String subject,long noticeId){
        UserAccount account=findSubject(subject);
        ModerationNotice notice=notices.findByIdAndRecipient_Id(noticeId,account.getId()).orElseThrow(() -> new ApiException(ErrorCode.NOTICE_NOT_FOUND));
        notice.markRead(storedPrecisionNow());
        return noticeResponse(notice);
    }

    /** Marca como leídos, en una sola sentencia, todos los avisos sin leer de la persona. */
    @Transactional
    public void markAllNoticesRead(String subject){notices.markAllRead(findSubject(subject).getId(),storedPrecisionNow());}

    /** El instante con la precisión que guarda PostgreSQL (microsegundos): lo que responde el marcado es lo que luego se lee. */
    private Instant storedPrecisionNow(){return clock.instant().truncatedTo(java.time.temporal.ChronoUnit.MICROS);}

    private static ModerationNoticeResponse noticeResponse(ModerationNotice n){return new ModerationNoticeResponse(n.getId(),ModerationTargetType.valueOf(n.getTargetType()),Long.parseLong(n.getTargetId()),n.getAction(),n.getReason(),n.getCreatedAt(),n.getReadAt());}

    /**
     * Protege el acceso administrativo: solo un administrador suspende a otro, y nunca a la única cuenta
     * administradora activa. El rol del actor se lee de la base de datos y no del token. Los administradores
     * activos se bloquean para escritura mientras dura la transacción, de modo que dos suspensiones
     * simultáneas entre los únicos administradores se serialicen y siempre quede uno activo.
     */
    private void protectAdministrator(String actor,UserAccount target) {
        if (!target.getRoles().contains(AccountRole.ADMIN)) return;
        if (!isAdministrator(actor)) throw new ApiException(ErrorCode.ADMIN_SUSPENSION_FORBIDDEN);
        if (target.getStatus()!=AccountStatus.ACTIVE) return;
        boolean otherActiveAdmin=accounts.findAllByRoleAndStatusForUpdate(AccountRole.ADMIN,AccountStatus.ACTIVE).stream()
                .anyMatch(admin->!admin.getId().equals(target.getId()));
        if (!otherActiveAdmin) throw new ApiException(ErrorCode.LAST_ACTIVE_ADMIN);
    }
    private boolean isAdministrator(String actor){
        try { return accounts.findWithRolesById(Long.parseLong(actor)).map(account->account.getRoles().contains(AccountRole.ADMIN)).orElse(false); }
        catch (NumberFormatException ex) { return false; }
    }
    private void audit(String actor,String type,String id,String action,String reason,Instant now){actions.save(new ModerationAction(actor,type,id,action,reason,now));}
    private void notice(UserAccount recipient,String type,String id,String action,String reason,Instant now){notices.save(new ModerationNotice(recipient,type,id,action,reason,now));}
    private UserAccount findAccount(long id){return accounts.findById(id).orElseThrow(()->new ApiException(ErrorCode.ACCOUNT_NOT_FOUND));}
    private UserAccount findSubject(String subject){try{return findAccount(Long.parseLong(subject));}catch(NumberFormatException ex){throw new ApiException(ErrorCode.ACCOUNT_NOT_FOUND);}}
    private static String requiredReason(String reason){if(reason==null||reason.isBlank())throw new ApiException(ErrorCode.REASON_REQUIRED);return reason.trim();}
    private static ModerationAppealResponse appealResponse(ModerationAppeal a){return new ModerationAppealResponse(a.getId(),a.getAppellant().getId(),ModerationTargetType.valueOf(a.getTargetType()),Long.parseLong(a.getTargetId()),a.getExplanation(),AppealStatus.valueOf(a.getStatus()),a.getCreatedAt(),a.getReviewedAt(),a.getResolutionReason());}
    private static ReportManagementResponse reportResponse(ModerationReport r,ReportTargetSummary target){return new ReportManagementResponse(r.getId(),r.getTargetType(),r.getTargetId(),r.getCategory(),r.getExplanation(),r.getStatus(),r.getCreatedAt(),target);}
}
