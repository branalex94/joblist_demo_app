package co.brandon.bolsatrabajo.moderation.api;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.moderation.dto.ModerationNoticeResponse;
@RestController
@RequestMapping("/api/notifications")
public class ModerationNoticeController {
    private final ModerationService moderation;
    public ModerationNoticeController(ModerationService moderation){this.moderation=moderation;}
    @GetMapping("/mine") public List<ModerationNoticeResponse> mine(Authentication auth){return moderation.notices(auth.getName());}
}
