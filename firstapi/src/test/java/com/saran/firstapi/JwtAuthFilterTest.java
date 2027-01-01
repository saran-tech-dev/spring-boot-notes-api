package com.saran.firstapi;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private RateLimitService rateLimitService;

    @Mock
    private Claims claims;

    @InjectMocks
    private JwtAuthFilter jwtAuthFilter;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void blockedLoginRequestReturns429WithRetryAfter() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/login");
        request.addHeader("X-Forwarded-For", "203.0.113.10, 10.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();

        when(rateLimitService.checkAuthLimit("203.0.113.10"))
                .thenReturn(new RateLimitService.RateLimitResult(false, 43L));
        when(rateLimitService.getAuthMaxRequests()).thenReturn(10);
        when(rateLimitService.getWindowSeconds()).thenReturn(60);

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertEquals(429, response.getStatus());
        assertEquals("43", response.getHeader("Retry-After"));
        assertTrue(response.getContentAsString().contains("\"retryAfterSeconds\":43"));
        assertNull(filterChain.getRequest());
    }

    @Test
    void validBearerTokenSetsAuthenticationAndAllowsNotes() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/notes");
        request.addHeader("Authorization", "Bearer valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();

        when(jwtService.parseClaim("valid-token")).thenReturn(claims);
        when(claims.getSubject()).thenReturn("rahul");
        when(claims.get("role", String.class)).thenReturn("USER");
        when(rateLimitService.checkApiLimit("rahul"))
                .thenReturn(new RateLimitService.RateLimitResult(true, 0L));

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertEquals("rahul", auth.getName());
        assertEquals("ROLE_USER", auth.getAuthorities().iterator().next().getAuthority());
        assertNotNull(filterChain.getRequest());
    }

    @Test
    void blockedNotesRequestReturns429() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/notes");
        request.addHeader("Authorization", "Bearer valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain filterChain = new MockFilterChain();

        when(jwtService.parseClaim("valid-token")).thenReturn(claims);
        when(claims.getSubject()).thenReturn("rahul");
        when(claims.get("role", String.class)).thenReturn("USER");
        when(rateLimitService.checkApiLimit("rahul"))
                .thenReturn(new RateLimitService.RateLimitResult(false, 25L));
        when(rateLimitService.getNotesMaxRequests()).thenReturn(60);
        when(rateLimitService.getWindowSeconds()).thenReturn(60);

        jwtAuthFilter.doFilterInternal(request, response, filterChain);

        assertEquals(429, response.getStatus());
        assertEquals("25", response.getHeader("Retry-After"));
        assertNull(filterChain.getRequest());
    }
}