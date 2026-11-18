package co.brandon.bolsatrabajo.moderation.api;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.moderation.dto.ModerationNoticeResponse;

@RestController
@RequestMapping("/api/notifications")
public class ModerationNoticeController {
    private final ModerationService moderation;

    public ModerationNoticeController(ModerationService moderation) {
        this.moderation = moderation;
    }

    @GetMapping("/mine")
    public ApiResponse<PageResponse<ModerationNoticeResponse>> mine(Authentication auth, Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(moderation.notices(auth.getName(),
                PageRequests.resolve(pageable, Sort.by(Sort.Direction.DESC, "createdAt")))));
    }
}
