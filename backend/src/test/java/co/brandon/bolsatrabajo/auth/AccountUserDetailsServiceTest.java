package co.brandon.bolsatrabajo.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.Clock;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import co.brandon.bolsatrabajo.auth.application.AccountUserDetailsService;
import co.brandon.bolsatrabajo.auth.domain.UserAccount;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;

@ExtendWith(MockitoExtension.class)
class AccountUserDetailsServiceTest {
    @Mock private UserAccountRepository repository;

    @Test
    void pendingAccountCannotAuthenticateButVerifiedAccountCan() {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "bcrypt-hash", Instant.now());
        when(repository.findByPhone(account.getPhone())).thenReturn(Optional.of(account));
        AccountUserDetailsService service = new AccountUserDetailsService(repository, Clock.systemUTC());

        assertThat(service.loadUserByUsername(account.getPhone()).isEnabled()).isFalse();
        account.verifyPhone(Instant.now());
        assertThat(service.loadUserByUsername(account.getPhone()).isEnabled()).isTrue();
    }

    @Test
    void missingPhoneUsesUsernameNotFoundException() {
        when(repository.findByPhone("+573009999999")).thenReturn(Optional.empty());
        AccountUserDetailsService service = new AccountUserDetailsService(repository, Clock.systemUTC());

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.loadUserByUsername("+573009999999"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void suspendedAndInactiveAccountsCannotAuthenticate() {
        UserAccount account = new UserAccount("Ana Torres", "+573001234567", "bcrypt-hash", Instant.now());
        account.verifyPhone(Instant.now());
        when(repository.findByPhone(account.getPhone())).thenReturn(Optional.of(account));
        AccountUserDetailsService service = new AccountUserDetailsService(repository, Clock.systemUTC());

        account.suspend(Instant.now());
        assertThat(service.loadUserByUsername(account.getPhone()).isAccountNonLocked()).isFalse();
        account.setStatus(AccountStatus.INACTIVE, Instant.now());
        assertThat(service.loadUserByUsername(account.getPhone()).isAccountNonExpired()).isFalse();
    }
}
