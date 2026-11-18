package co.brandon.bolsatrabajo.moderation.api;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.moderation.application.ModerationService;
import co.brandon.bolsatrabajo.moderation.dto.AppealRequest;
import co.brandon.bolsatrabajo.moderation.dto.ModerationAppealResponse;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/appeals")
public class AppealController {
    private final ModerationService moderation;

    public AppealController(ModerationService moderation) {
        this.moderation = moderation;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ModerationAppealResponse> submit(Authentication auth,
            @Valid @RequestBody AppealRequest request) {
        return ApiResponse.created(moderation.submitAppeal(auth.getName(), request));
    }
}
