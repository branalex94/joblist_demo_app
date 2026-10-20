package co.brandon.bolsatrabajo.auth.application;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
@Service
public class AccountAdministrationService {
    private final UserAccountRepository accounts;
    public AccountAdministrationService(UserAccountRepository accounts){this.accounts=accounts;}
    @Transactional(readOnly=true)
    public List<AccountManagementResponse> all(){return accounts.findAll().stream().map(a->new AccountManagementResponse(a.getId(),a.getFullName(),a.getPhone(),a.isPhoneVerified(),a.getStatus(),a.getRoles(),a.getSuspendedUntil(),a.getSuspensionReason())).toList();}
}
