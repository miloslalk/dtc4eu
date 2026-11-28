package eu.dtc4eu.website.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import eu.dtc4eu.website.common.error.ApiError;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Resolves the Bearer access token into an authenticated CMS principal. The
 * user is reloaded from the DB on each request so deactivation and role
 * changes take effect immediately. While a password change is required (V6),
 * only reading oneself and changing the password are allowed.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final Set<String> ALLOWED_DURING_PASSWORD_CHANGE =
            Set.of("/api/admin/auth/me", "/api/admin/auth/me/password");

    private final JwtService jwtService;
    private final AdminUserDetailsService userDetailsService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                Claims claims = jwtService.parse(header.substring(BEARER_PREFIX.length()));
                if (jwtService.isAccessToken(claims)) {
                    AdminUserDetails user = userDetailsService.loadUserByUsername(claims.getSubject());
                    if (user.isEnabled() && user.getUser().isMustChangePassword()
                            && !ALLOWED_DURING_PASSWORD_CHANGE.contains(
                                    request.getRequestURI().substring(request.getContextPath().length()))) {
                        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                        response.setContentType("application/json");
                        objectMapper.writeValue(response.getOutputStream(), ApiError.of(
                                HttpServletResponse.SC_FORBIDDEN, "Forbidden", "Password change required",
                                request.getRequestURI()));
                        return;
                    }
                    if (user.isEnabled()) {
                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
                        authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                        SecurityContextHolder.getContext().setAuthentication(authentication);
                    }
                }
            } catch (JwtException | UsernameNotFoundException ignored) {
                // request proceeds unauthenticated; the entry point produces the 401
            }
        }
        chain.doFilter(request, response);
    }
}
