package com.flagkit.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flagkit.domain.Domain;
import com.flagkit.persistence.ConsoleDocRow;
import com.flagkit.persistence.ConsoleStore;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class EnvironmentKeyFilter extends OncePerRequestFilter {
    public static final String ENVIRONMENT_ID = "flagkit.environmentId";
    public static final String CONSOLE_API_KEY = "flagkit.consoleApiKey";
    private final Domain.Tenancy tenancy;
    private final ConsoleStore console;
    private final ObjectMapper json;

    public EnvironmentKeyFilter(Domain.Tenancy tenancy, ConsoleStore console, ObjectMapper json) {
        this.tenancy = tenancy;
        this.console = console;
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!FlagsPaths.matches(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }
        String key = request.getHeader("X-Environment-Key");
        var environment = key == null ? java.util.Optional.<Domain.Environment>empty() : tenancy.findByApiKey(key);
        if (environment.isPresent()) {
            request.setAttribute(ENVIRONMENT_ID, environment.get().id());
            filterChain.doFilter(request, response);
            return;
        }
        if (consoleEnvironment(key)) {
            request.setAttribute(CONSOLE_API_KEY, key);
            filterChain.doFilter(request, response);
            return;
        }
        response.setStatus(401);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"unauthorized\"}");
    }

    private boolean consoleEnvironment(String key) {
        if (key == null || key.isBlank()) {
            return false;
        }
        for (ConsoleDocRow row : console.list("environment", null)) {
            try {
                if (key.equals(json.readTree(row.body == null ? "{}" : row.body).path("api_key").asText())) {
                    return true;
                }
            } catch (Exception ignored) {
                // skip documents that are not JSON
            }
        }
        return false;
    }
}
