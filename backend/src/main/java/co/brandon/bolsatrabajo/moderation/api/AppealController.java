package co.brandon.bolsatrabajo.moderation.api;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.moderation.dto.AppealRequest;
import co.brandon.bolsatrabajo.moderation.dto.ModerationAppealResponse;
import jakarta.validation.Valid;
@RestController
@RequestMapping("/api/appeals")
public class AppealController {
    private final ModerationService moderation;
    public AppealController(ModerationService moderation){this.moderation=moderation;}
    @PostMapping public ModerationAppealResponse submit(Authentication auth,@Valid @RequestBody AppealRequest request){return moderation.submitAppeal(auth.getName(),request);}
}
