package co.brandon.bolsatrabajo.moderation.api;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import co.brandon.bolsatrabajo.moderation.application.AccountAdministrationService;
import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
import co.brandon.bolsatrabajo.common.web.ApiResponse;
import co.brandon.bolsatrabajo.common.web.PageRequests;
import co.brandon.bolsatrabajo.common.web.PageResponse;

@RestController
@RequestMapping("/api/admin/accounts")
@PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
public class AdminAccountController {
    private static final Sort DEFAULT_SORT = Sort.by("id");

    private final AccountAdministrationService accounts;

    public AdminAccountController(AccountAdministrationService accounts) {
        this.accounts = accounts;
    }

    @GetMapping
    public ApiResponse<PageResponse<AccountManagementResponse>> all(Pageable pageable) {
        return ApiResponse.ok(PageResponse.of(accounts.all(PageRequests.resolve(pageable, DEFAULT_SORT))));
    }
}
