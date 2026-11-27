package co.brandon.bolsatrabajo.moderation.application;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.dto.AccountManagementResponse;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import co.brandon.bolsatrabajo.moderation.persistence.ModerationActionRepository;

/**
 * Las cuentas tal como las ve la administración. Vive en `moderation` porque cada cuenta informa cuántas advertencias
 * tiene y esas son acciones `WARN` del historial de moderación: `moderation` conoce `auth`, no al revés.
 */
@Service
public class AccountAdministrationService {
    private static final String USER = "USER";
    private static final String WARN = "WARN";

    private final UserAccountRepository accounts;
    private final ModerationActionRepository actions;

    public AccountAdministrationService(UserAccountRepository accounts, ModerationActionRepository actions) {
        this.accounts = accounts;
        this.actions = actions;
    }

    /** Una página de cuentas con sus advertencias, contadas con una sola consulta agrupada por página. */
    @Transactional(readOnly = true)
    public Page<AccountManagementResponse> all(Pageable pageable) {
        Page<UserAccount> page = accounts.findAll(pageable);
        List<String> ids = page.getContent().stream().map(account -> String.valueOf(account.getId())).toList();
        Map<String, Long> warnings = ids.isEmpty() ? Map.of() : actions.countByTargetIds(USER, WARN, ids).stream()
                .collect(Collectors.toMap(ModerationActionRepository.ActionCount::getTargetId,
                        ModerationActionRepository.ActionCount::getTotal));
        return page.map(account -> response(account, warnings.getOrDefault(String.valueOf(account.getId()), 0L)));
    }

    /** Una cuenta con sus advertencias; la reutilizan las acciones de moderación sobre cuentas. */
    @Transactional(readOnly = true)
    public AccountManagementResponse response(UserAccount account) {
        return response(account, actions.countByTargetTypeAndTargetIdAndAction(USER, String.valueOf(account.getId()), WARN));
    }

    private static AccountManagementResponse response(UserAccount account, long warningCount) {
        return new AccountManagementResponse(account.getId(), account.getFullName(), account.getPhone(),
                account.isPhoneVerified(), account.getStatus(),
                account.getRoles().stream().map(Enum::name).sorted().toList(), account.getSuspendedUntil(),
                account.getSuspensionReason(), warningCount);
    }
}
