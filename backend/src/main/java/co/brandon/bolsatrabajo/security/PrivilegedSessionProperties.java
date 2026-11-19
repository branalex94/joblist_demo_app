package co.brandon.bolsatrabajo.security;

import java.time.Duration;
import java.util.Collection;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import co.brandon.bolsatrabajo.auth.domain.AccountRole;

/**
 * Duración de la sesión de las cuentas privilegiadas ({@code ADMIN} y {@code MODERATOR}): inactividad máxima,
 * duración absoluta desde el login y vigencia del token de acceso. Es el único lugar donde se leen esas
 * propiedades y donde se define qué roles son privilegiados. Falla el arranque si los valores no son coherentes.
 */
@Component
public class PrivilegedSessionProperties {
    private static final Set<String> PRIVILEGED_ROLES = Set.of(AccountRole.ADMIN.name(), AccountRole.MODERATOR.name());

    private final Duration idleTimeout;
    private final Duration absoluteLifetime;
    private final Duration accessTokenTtl;

    public PrivilegedSessionProperties(
            @Value("${security.session.privileged.idle-timeout:PT15M}") Duration idleTimeout,
            @Value("${security.session.privileged.absolute-lifetime:PT8H}") Duration absoluteLifetime,
            @Value("${security.session.privileged.access-token-ttl:PT5M}") Duration accessTokenTtl) {
        requirePositive(idleTimeout, "security.session.privileged.idle-timeout");
        requirePositive(absoluteLifetime, "security.session.privileged.absolute-lifetime");
        requirePositive(accessTokenTtl, "security.session.privileged.access-token-ttl");
        if (idleTimeout.compareTo(accessTokenTtl) <= 0) {
            throw new IllegalStateException("security.session.privileged.idle-timeout (" + idleTimeout
                    + ") debe ser mayor que security.session.privileged.access-token-ttl (" + accessTokenTtl + ").");
        }
        if (absoluteLifetime.compareTo(idleTimeout) < 0) {
            throw new IllegalStateException("security.session.privileged.absolute-lifetime (" + absoluteLifetime
                    + ") no puede ser menor que security.session.privileged.idle-timeout (" + idleTimeout + ").");
        }
        this.idleTimeout = idleTimeout;
        this.absoluteLifetime = absoluteLifetime;
        this.accessTokenTtl = accessTokenTtl;
    }

    /** Una cuenta es privilegiada si tiene {@code ADMIN} o {@code MODERATOR}. */
    public static boolean isPrivileged(Collection<String> roles) {
        return roles.stream().anyMatch(PRIVILEGED_ROLES::contains);
    }

    public Duration idleTimeout() { return idleTimeout; }
    public Duration absoluteLifetime() { return absoluteLifetime; }
    public Duration accessTokenTtl() { return accessTokenTtl; }

    private static void requirePositive(Duration value, String property) {
        if (value == null || value.isZero() || value.isNegative()) {
            throw new IllegalStateException(property + " debe ser una duración positiva (por ejemplo PT15M).");
        }
    }
}
