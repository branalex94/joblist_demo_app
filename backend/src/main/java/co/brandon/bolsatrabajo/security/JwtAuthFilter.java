package co.brandon.bolsatrabajo.security;

import java.io.IOException;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.JwtException;
import co.brandon.bolsatrabajo.auth.domain.AccountRole;
import co.brandon.bolsatrabajo.auth.domain.AccountStatus;
import co.brandon.bolsatrabajo.auth.persistence.UserAccountRepository;
import java.time.Clock;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserAccountRepository accounts;
    private final Clock clock;

    public JwtAuthFilter(JwtService jwtService, UserAccountRepository accounts, Clock clock) {
        this.jwtService = jwtService;
        this.accounts = accounts;
        this.clock = clock;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            String token = header.substring(7).trim();
            try {
                if (!token.isEmpty() && jwtService.isValid(token)) {
                    String subject = jwtService.subject(token);
                    boolean appealSubmission = "POST".equalsIgnoreCase(request.getMethod())
                            && "/api/appeals".equals(request.getRequestURI());
                    // En las rutas administrativas los roles son los que la cuenta tiene ahora, no los del token, de modo
                    // que retirar o cambiar un rol surte efecto en la siguiente petición. Es la misma lectura de la cuenta
                    // que ya se hace en cada petición, con los roles cargados.
                    boolean adminRoute = request.getRequestURI().startsWith("/api/admin/");
                    long accountId = Long.parseLong(subject);
                    var account = (adminRoute ? accounts.findWithRolesById(accountId) : accounts.findById(accountId))
                            .orElse(null);
                    if (account != null && account.restoreExpiredSuspension(clock.instant())) accounts.save(account);
                    if (account == null || (!appealSubmission && account.getStatus() != AccountStatus.ACTIVE)
                            || (appealSubmission && account.getStatus() != AccountStatus.SUSPENDED
                                    && account.getStatus() != AccountStatus.ACTIVE)) {
                        SecurityContextHolder.clearContext();
                        chain.doFilter(request, response);
                        return;
                    }
                    List<String> roles = adminRoute
                            ? account.getRoles().stream().map(AccountRole::name).toList()
                            : jwtService.roles(token);
                    var authorities = roles.stream()
                            .map(role -> new SimpleGrantedAuthority("ROLE_" + role)).toList();
                    var authentication = UsernamePasswordAuthenticationToken.authenticated(subject, null, authorities);
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                } else {
                    SecurityContextHolder.clearContext();
                }
            } catch (JwtException | IllegalArgumentException exception) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
