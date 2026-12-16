package com.example.ClientPulse.security;

import com.example.ClientPulse.user.Role;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationFilterTest {

    private static final String SECRET =
            "TestSecretKeyThatIsAtLeast32BytesLongForHS256UnitTesting!";

    private final JwtService jwtService = new JwtService(SECRET, Duration.ofHours(1));
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void populatesPrincipalAndAuthorityFromValidToken() throws Exception {
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateToken(userId, "jane@example.com", Role.ADMIN);
        MockHttpServletRequest request = requestFor("GET", "/api/customers");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isInstanceOf(AuthenticatedUser.class);

        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        assertThat(principal.id()).isEqualTo(userId);
        assertThat(principal.email()).isEqualTo("jane@example.com");
        assertThat(principal.role()).isEqualTo(Role.ADMIN);
        assertThat(authentication.getAuthorities())
                .extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_ADMIN");
        assertThat(chain.getRequest()).isSameAs(request);
    }

    @Test
    void leavesRequestUnauthenticatedWhenTokenMissing() throws Exception {
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(requestFor("GET", "/api/customers"), new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void leavesRequestUnauthenticatedWhenTokenMalformed() throws Exception {
        MockHttpServletRequest request = requestFor("GET", "/api/customers");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt");
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void leavesRequestUnauthenticatedWhenTokenExpired() throws Exception {
        JwtService expiredIssuer = new JwtService(SECRET, Duration.ofSeconds(-1));
        String expiredToken =
                expiredIssuer.generateToken(UUID.randomUUID(), "jane@example.com", Role.USER);
        MockHttpServletRequest request = requestFor("GET", "/api/customers");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void skipsPublicAuthPaths() throws Exception {
        for (String path : new String[] {"/api/auth/register", "/api/auth/login"}) {
            MockHttpServletRequest request = requestFor("POST", path);
            request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt");
            MockFilterChain chain = new MockFilterChain();

            filter.doFilter(request, new MockHttpServletResponse(), chain);

            assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
            assertThat(chain.getRequest()).isSameAs(request);
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void authenticatesCurrentAccountPathFromValidToken() throws Exception {
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateToken(userId, "jane@example.com", Role.USER);
        MockHttpServletRequest request = requestFor("GET", "/api/auth/me");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        assertThat(principal.id()).isEqualTo(userId);
        assertThat(principal.role()).isEqualTo(Role.USER);
        assertThat(chain.getRequest()).isSameAs(request);
    }

    @Test
    void doesNotSkipPublicAuthPathForNonPostRequest() throws Exception {
        UUID userId = UUID.randomUUID();
        String token = jwtService.generateToken(userId, "jane@example.com", Role.USER);
        MockHttpServletRequest request = requestFor("GET", "/api/auth/login");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, new MockHttpServletResponse(), chain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(((AuthenticatedUser) authentication.getPrincipal()).id()).isEqualTo(userId);
        assertThat(chain.getRequest()).isSameAs(request);
    }

    private static MockHttpServletRequest requestFor(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        return request;
    }
}
