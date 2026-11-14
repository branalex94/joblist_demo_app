package co.brandon.bolsatrabajo.auth.application;

import java.time.Clock;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;

@Service
public class AccountUserDetailsService implements UserDetailsService {
    private final UserAccountRepository repository;
    private final Clock clock;

    public AccountUserDetailsService(UserAccountRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public UserDetails loadUserByUsername(String phone) throws UsernameNotFoundException {
        var account = repository.findByPhone(phone)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));
        if (account.restoreExpiredSuspension(clock.instant())) repository.save(account);
        return User.withUsername(account.getPhone())
                .password(account.getPasswordHash())
                .authorities(account.getRoles().stream().map(AccountRole::name)
                        .map(role -> "ROLE_" + role).toArray(String[]::new))
                .disabled(!account.isPhoneVerified() || account.getStatus() == AccountStatus.PENDING_VERIFICATION)
                .accountLocked(account.getStatus() == AccountStatus.SUSPENDED)
                .accountExpired(account.getStatus() == AccountStatus.INACTIVE)
                .build();
    }
}
