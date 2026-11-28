package eu.dtc4eu.website.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import eu.dtc4eu.website.adminuser.entity.AdminUser;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** The password-change gate matches paths inside the application, whatever context path it runs under. */
class JwtAuthenticationFilterTest {

    private final JwtService jwtService = mock(JwtService.class);
    private final AdminUserDetailsService userDetailsService = mock(AdminUserDetailsService.class);
    private final JwtAuthenticationFilter filter =
            new JwtAuthenticationFilter(jwtService, userDetailsService, new ObjectMapper().findAndRegisterModules());

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest flaggedRequest(String uri) {
        Claims claims = mock(Claims.class);
        when(claims.getSubject()).thenReturn("webadmin");
        when(jwtService.parse("token")).thenReturn(claims);
        when(jwtService.isAccessToken(claims)).thenReturn(true);
        AdminUser user = new AdminUser();
        user.setUsername("webadmin");
        user.setPasswordHash("x");
        user.setRole(AdminUser.Role.ADMIN);
        user.setMustChangePassword(true);
        when(userDetailsService.loadUserByUsername("webadmin")).thenReturn(new AdminUserDetails(user));

        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.setContextPath("/cms");
        request.addHeader("Authorization", "Bearer token");
        return request;
    }

    @Test
    void thePasswordChangeStaysReachableUnderAContextPath() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(flaggedRequest("/cms/api/admin/auth/me/password"), response, chain);

        verify(chain).doFilter(any(), any());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
    }

    @Test
    void everythingElseStaysBlockedUnderAContextPath() throws Exception {
        FilterChain chain = mock(FilterChain.class);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(flaggedRequest("/cms/api/admin/pages"), response, chain);

        verify(chain, never()).doFilter(any(), any());
        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("Password change required");
    }
}
