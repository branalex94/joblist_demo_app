package co.brandon.bolsatrabajo.moderation.application;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.persistence.RefreshTokenRepository;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.moderation.domain.*;
import co.brandon.bolsatrabajo.moderation.dto.*;
import co.brandon.bolsatrabajo.moderation.persistence.*;
import co.brandon.bolsatrabajo.offers.domain.JobOffer;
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
    private final Clock clock;
    public ModerationService(UserAccountRepository accounts, JobOfferRepository offers, ModerationReportRepository reports,
            ModerationAppealRepository appeals, ModerationActionRepository actions, ModerationNoticeRepository notices,
            RefreshTokenRepository sessions, Clock clock) {
        this.accounts=accounts; this.offers=offers; this.reports=reports; this.appeals=appeals; this.actions=actions;
        this.notices=notices; this.sessions=sessions; this.clock=clock;
    }

    @Transactional
    public void moderateOffer(String actor, long offerId, String action, String reason) {
        String normalized=requiredReason(reason); JobOffer offer=offers.findById(offerId).orElseThrow(() -> notFound("Offer not found")); Instant now=clock.instant();
        try { offer.moderate(action, normalized, now); } catch (IllegalStateException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT, ex.getMessage()); }
        audit(actor,"OFFER",String.valueOf(offerId),action,normalized,now); notice(offer.getAuthor(),"OFFER",String.valueOf(offerId),action,normalized,now);
    }

    @Transactional
    public void suspendAccount(String actor,long accountId,Instant until,String reason) {
        String normalized=requiredReason(reason); UserAccount account=findAccount(accountId); Instant now=clock.instant();
        if (until != null && !until.isAfter(now)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Suspension end must be in the future");
        protectAdministrator(actor,account);
        account.suspend(now,until,normalized); sessions.revokeAllBySubject(String.valueOf(accountId));
        actions.save(new ModerationAction(actor,"USER",String.valueOf(accountId),"SUSPENDED",normalized,now,until));
        notice(account,"USER",String.valueOf(accountId),"SUSPENDED",normalized,now);
    }

    @Transactional
    public void restoreAccount(String actor,long accountId,String reason) {
        String normalized=requiredReason(reason); UserAccount account=findAccount(accountId); Instant now=clock.instant(); account.setStatus(AccountStatus.ACTIVE,now);
        audit(actor,"USER",String.valueOf(accountId),"RESTORED",normalized,now); notice(account,"USER",String.valueOf(accountId),"RESTORED",normalized,now);
    }

    @Transactional
    public void resolveReport(String actor,long reportId,String decision,String reason) {
        String normalized=requiredReason(reason); ModerationReport report=reports.findById(reportId).orElseThrow(() -> notFound("Report not found"));
        ReportStatus status=switch(decision){case "RESOLVE"->ReportStatus.RESOLVED;case "DISMISS"->ReportStatus.DISMISSED;default->throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Decision must be RESOLVE or DISMISS");};
        try { report.resolve(status,actor,normalized,clock.instant()); } catch(IllegalStateException ex){throw new ResponseStatusException(HttpStatus.CONFLICT,ex.getMessage());}
        audit(actor,"REPORT",String.valueOf(reportId),decision,normalized,clock.instant());
        // Notify only the reporter. This communicates resolution without exposing reporter identity to the target.
        notice(report.getReporter(),"REPORT",String.valueOf(reportId),decision,normalized,clock.instant());
    }

    @Transactional
    public ModerationAppealResponse submitAppeal(String subject,AppealRequest request) {
        UserAccount account=findSubject(subject); String type=request.targetType().trim().toUpperCase(); String id=String.valueOf(request.targetId());
        boolean allowed;
        if ("USER".equals(type)) allowed=String.valueOf(account.getId()).equals(id) && account.getStatus()==AccountStatus.SUSPENDED;
        else if ("OFFER".equals(type)) { JobOffer offer=offers.findById(request.targetId()).orElseThrow(()->notFound("Offer not found")); allowed=offer.getAuthor().getId().equals(account.getId()) && (offer.getStatus()==OfferStatus.REJECTED || offer.getStatus()==OfferStatus.HIDDEN); }
        else throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Appeals support USER or OFFER targets");
        if(!allowed) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"You cannot appeal this target");
        if(appeals.existsByAppellant_IdAndTargetTypeAndTargetIdAndStatus(account.getId(),type,id,"OPEN")) throw new ResponseStatusException(HttpStatus.CONFLICT,"An open appeal already exists");
        ModerationAppeal saved=appeals.save(new ModerationAppeal(account,type,id,request.explanation().trim(),clock.instant()));
        audit(subject,type,id,"APPEAL_SUBMITTED",request.explanation().trim(),clock.instant()); return appealResponse(saved);
    }

    @Transactional(readOnly=true)
    public List<ModerationAppealResponse> appealQueue(){return appeals.findAllByStatusOrderByCreatedAtAsc("OPEN").stream().map(ModerationService::appealResponse).toList();}

    @Transactional(readOnly=true)
    public List<ModerationActionResponse> actionHistory(){return actions.findAllByOrderByCreatedAtDesc().stream().map(a->new ModerationActionResponse(a.getId(),a.getActorId(),a.getTargetType(),a.getTargetId(),a.getAction(),a.getReason(),a.getCreatedAt())).toList();}

    @Transactional(readOnly=true)
    public List<ReportManagementResponse> reportQueue(){return reports.findAllByStatusOrderByCreatedAtAsc(ReportStatus.OPEN).stream().map(r->new ReportManagementResponse(r.getId(),r.getTargetType(),r.getTargetId(),r.getCategory(),r.getExplanation(),r.getStatus(),r.getCreatedAt())).toList();}

    @Transactional
    public ModerationAppealResponse resolveAppeal(String actor,long appealId,String decision,String reason) {
        String normalized=requiredReason(reason); ModerationAppeal appeal=appeals.findById(appealId).orElseThrow(()->notFound("Appeal not found"));
        String result=switch(decision){case "ACCEPT"->"ACCEPTED";case "REJECT"->"REJECTED";default->throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Decision must be ACCEPT or REJECT");};
        try{appeal.resolve(result,actor,normalized,clock.instant());}catch(IllegalStateException ex){throw new ResponseStatusException(HttpStatus.CONFLICT,ex.getMessage());}
        Instant now=clock.instant();
        if("ACCEPTED".equals(result)) {
            if("USER".equals(appeal.getTargetType())) { UserAccount account=findAccount(Long.parseLong(appeal.getTargetId())); account.setStatus(AccountStatus.ACTIVE,now); }
            else offers.findById(Long.parseLong(appeal.getTargetId())).ifPresent(offer->{ try{offer.moderate("RESTORE",normalized,now);}catch(IllegalStateException ignored){ } });
        }
        audit(actor,"APPEAL",String.valueOf(appealId),result,normalized,now); notice(appeal.getAppellant(),appeal.getTargetType(),appeal.getTargetId(),"APPEAL_"+result,normalized,now);
        return appealResponse(appeal);
    }

    @Transactional(readOnly=true)
    public List<ModerationNoticeResponse> notices(String subject){UserAccount account=findSubject(subject); return notices.findAllByRecipient_IdOrderByCreatedAtDesc(account.getId()).stream().map(n->new ModerationNoticeResponse(n.getId(),n.getTargetType(),n.getTargetId(),n.getAction(),n.getReason(),n.getCreatedAt(),n.getReadAt())).toList();}

    /**
     * Protege el acceso administrativo: solo un administrador suspende a otro, y nunca a la única cuenta
     * administradora activa. El rol del actor se lee de la base de datos y no del token. Los administradores
     * activos se bloquean para escritura mientras dura la transacción, de modo que dos suspensiones
     * simultáneas entre los únicos administradores se serialicen y siempre quede uno activo.
     */
    private void protectAdministrator(String actor,UserAccount target) {
        if (!target.getRoles().contains(AccountRole.ADMIN)) return;
        if (!isAdministrator(actor)) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Only an administrator can suspend an administrator account");
        if (target.getStatus()!=AccountStatus.ACTIVE) return;
        boolean otherActiveAdmin=accounts.findAllByRoleAndStatusForUpdate(AccountRole.ADMIN,AccountStatus.ACTIVE).stream()
                .anyMatch(admin->!admin.getId().equals(target.getId()));
        if (!otherActiveAdmin) throw new ResponseStatusException(HttpStatus.CONFLICT,"Cannot suspend the last active administrator");
    }
    private boolean isAdministrator(String actor){
        try { return accounts.findWithRolesById(Long.parseLong(actor)).map(account->account.getRoles().contains(AccountRole.ADMIN)).orElse(false); }
        catch (NumberFormatException ex) { return false; }
    }
    private void audit(String actor,String type,String id,String action,String reason,Instant now){actions.save(new ModerationAction(actor,type,id,action,reason,now));}
    private void notice(UserAccount recipient,String type,String id,String action,String reason,Instant now){notices.save(new ModerationNotice(recipient,type,id,action,reason,now));}
    private UserAccount findAccount(long id){return accounts.findById(id).orElseThrow(()->notFound("Account not found"));}
    private UserAccount findSubject(String subject){try{return findAccount(Long.parseLong(subject));}catch(NumberFormatException ex){throw notFound("Account not found");}}
    private static String requiredReason(String reason){if(reason==null||reason.isBlank())throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"A reason is required");return reason.trim();}
    private static ResponseStatusException notFound(String message){return new ResponseStatusException(HttpStatus.NOT_FOUND,message);}
    private static ModerationAppealResponse appealResponse(ModerationAppeal a){return new ModerationAppealResponse(a.getId(),a.getAppellant().getId(),a.getTargetType(),a.getTargetId(),a.getExplanation(),a.getStatus(),a.getCreatedAt(),a.getReviewedAt(),a.getResolutionReason());}
}
