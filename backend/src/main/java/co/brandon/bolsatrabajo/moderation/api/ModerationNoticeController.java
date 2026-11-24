package co.brandon.bolsatrabajo.moderation.api;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.moderation.dto.ModerationNoticeResponse;
import co.brandon.bolsatrabajo.moderation.dto.UnreadNoticesResponse;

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

    @GetMapping("/mine/unread-count")
    public ApiResponse<UnreadNoticesResponse> unreadCount(Authentication auth) {
        return ApiResponse.ok(moderation.unreadNoticeCount(auth.getName()));
    }

    /** Se declara antes que {@code /{id}/read}: el literal {@code mine} nunca se interpreta como un id. */
    @PatchMapping("/mine/read")
    public ApiResponse<Void> markAllRead(Authentication auth) {
        moderation.markAllNoticesRead(auth.getName());
        return ApiResponse.empty();
    }

    @PatchMapping("/{id}/read")
    public ApiResponse<ModerationNoticeResponse> markRead(Authentication auth, @PathVariable long id) {
        return ApiResponse.ok(moderation.markNoticeRead(auth.getName(), id));
    }
}
