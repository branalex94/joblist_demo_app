package co.brandon.bolsatrabajo.auth.api;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import co.brandon.bolsatrabajo.auth.application.AccountAdministrationService;
import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
@RestController
@RequestMapping("/api/admin/accounts")
@PreAuthorize("hasAnyRole('ADMIN','MODERATOR')")
public class AdminAccountController {
    private final AccountAdministrationService accounts;
    public AdminAccountController(AccountAdministrationService accounts){this.accounts=accounts;}
    @GetMapping public List<AccountManagementResponse> all(){return accounts.all();}
}
