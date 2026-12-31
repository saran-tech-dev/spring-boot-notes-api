package com.saran.firstapi;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final RateLimitService rateLimitService;

    public JwtAuthFilter(JwtService jwtService, RateLimitService rateLimitService) {
        this.jwtService = jwtService;
        this.rateLimitService = rateLimitService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader("Authorization");

        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(7).trim();

        try {
            Claims claims = jwtService.parseClaim(token);
            String username = claims.getSubject();
            String role = claims.get("role", String.class);

            if (username != null && role != null
                    && SecurityContextHolder.getContext().getAuthentication() == null) {
                String authority = role.startsWith("ROLE_") ? role : "ROLE_" + role;
                var authToken = new UsernamePasswordAuthenticationToken(
                        username,
                        null,
                        List.of(new SimpleGrantedAuthority(authority))
                );
                authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authToken);
            }
        } catch (JwtException | IllegalArgumentException ex) {
            SecurityContextHolder.clearContext();
        }

        Authentication currentAuth = SecurityContextHolder.getContext().getAuthentication();
        String path = request.getRequestURI();
        if (currentAuth != null && (path.equals("/notes") || path.startsWith("/notes/"))) {
            String username = currentAuth.getName();
            if (!rateLimitService.isAllowed(username)) {
                response.setStatus(429);
                response.setHeader("Retry-After", String.valueOf(rateLimitService.getWindowSeconds()));
                response.setContentType("application/json");
                response.getWriter().write(
                        "{\"error\":\"Too Many Requests: limit is "
                                + rateLimitService.getMaxRequests()
                                + " requests per "
                                + rateLimitService.getWindowSeconds()
                                + " seconds\"}"
                );
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}