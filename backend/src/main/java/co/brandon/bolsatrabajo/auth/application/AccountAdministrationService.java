package co.brandon.bolsatrabajo.auth.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;

@Service
public class AccountAdministrationService {
    private final UserAccountRepository accounts;

    public AccountAdministrationService(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @Transactional(readOnly = true)
    public Page<AccountManagementResponse> all(Pageable pageable) {
        return accounts.findAll(pageable).map(AccountAdministrationService::response);
    }

    /** La cuenta tal como la ve la administración; la reutilizan las acciones de moderación sobre cuentas. */
    public static AccountManagementResponse response(UserAccount account) {
        return new AccountManagementResponse(account.getId(), account.getFullName(), account.getPhone(),
                account.isPhoneVerified(), account.getStatus(),
                account.getRoles().stream().map(Enum::name).sorted().toList(), account.getSuspendedUntil(),
                account.getSuspensionReason());
    }
}
