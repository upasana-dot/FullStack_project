package com.teamup.auth.security;

import com.teamup.auth.model.UserAccount;
import com.teamup.auth.repository.UserAccountRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Validates Bearer JWT tokens on incoming HTTP requests and syncs live
 * role/suspension state.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserAccountRepository userAccountRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UserAccountRepository userAccountRepository) {
        this.jwtService = jwtService;
        this.userAccountRepository = userAccountRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(7).trim();
            try {
                AuthPrincipal parsed = jwtService.parseAndValidate(token);
                UserAccount account = userAccountRepository.findById(parsed.getUserId()).orElse(null);
                if (account != null && account.isEnabled() && !account.isSuspended()) {
                    AuthPrincipal livePrincipal = new AuthPrincipal(
                            account.getId(),
                            account.getEmail(),
                            account.getRole());
                    UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                            livePrincipal,
                            null,
                            livePrincipal.getAuthorities());
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (IllegalArgumentException ignored) {
                // Unauthenticated context will be handled by SecurityFilterChain entry point on
                // protected routes.
            }
        }
        filterChain.doFilter(request, response);
    }
}
