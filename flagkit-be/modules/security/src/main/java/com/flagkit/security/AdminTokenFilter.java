package com.flagkit.security;

import com.flagkit.application.Tokens;
import com.flagkit.domain.ApiException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class AdminTokenFilter extends OncePerRequestFilter {
    private final Tokens tokens;

    public AdminTokenFilter(Tokens tokens) {
        this.tokens = tokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if (FlagsPaths.matches(path)) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = tokenValue(request.getHeader("Authorization"));
        if (token != null) {
            try {
                String userId = tokens.parse(token);
                var authentication = new UsernamePasswordAuthenticationToken(userId, null, List.of());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (ApiException exception) {
                if (!FlagsPaths.isPublic(path)) {
                    response.setStatus(401);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"unauthorized\"}");
                    return;
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private static String tokenValue(String header) {
        if (header == null) {
            return null;
        }
        if (header.startsWith("Bearer ")) {
            return header.substring("Bearer ".length());
        }
        if (header.startsWith("Token ")) {
            return header.substring("Token ".length());
        }
        return null;
    }
}
