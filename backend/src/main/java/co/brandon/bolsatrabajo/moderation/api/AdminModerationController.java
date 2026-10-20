package co.brandon.bolsatrabajo.moderation.api;

import java.time.Instant;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.moderation.dto.*;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('ADMIN', 'MODERATOR')")
public class AdminModerationController {
    private final ModerationService moderation;
    public AdminModerationController(ModerationService moderation){this.moderation=moderation;}
    @PatchMapping("/offers/{id}/moderation")
    public void moderateOffer(Authentication auth,@PathVariable long id,@RequestParam String action,@Valid @RequestBody ModerationActionRequest request){moderation.moderateOffer(auth.getName(),id,action.toUpperCase(),request.reason());}
    @PatchMapping("/accounts/{id}/suspension")
    public void suspend(Authentication auth,@PathVariable long id,@Valid @RequestBody SuspendAccountRequest request){moderation.suspendAccount(auth.getName(),id,request.suspendedUntil(),request.reason());}
    @PatchMapping("/accounts/{id}/restore")
    public void restore(Authentication auth,@PathVariable long id,@Valid @RequestBody ModerationActionRequest request){moderation.restoreAccount(auth.getName(),id,request.reason());}
    @PatchMapping("/reports/{id}/resolution")
    public void resolveReport(Authentication auth,@PathVariable long id,@Valid @RequestBody ModerationDecisionRequest request){moderation.resolveReport(auth.getName(),id,request.decision().toUpperCase(),request.reason());}
    @GetMapping("/appeals/queue")
    public List<ModerationAppealResponse> appeals(){return moderation.appealQueue();}
    @GetMapping("/reports")
    public List<ReportManagementResponse> reports(){return moderation.reportQueue();}
    @GetMapping("/actions")
    public List<ModerationActionResponse> actions(){return moderation.actionHistory();}
    @PatchMapping("/appeals/{id}/resolution")
    public ModerationAppealResponse resolveAppeal(Authentication auth,@PathVariable long id,@Valid @RequestBody ModerationDecisionRequest request){return moderation.resolveAppeal(auth.getName(),id,request.decision().toUpperCase(),request.reason());}
}
