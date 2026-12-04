package com.flagkit.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.flagkit.application.Tokens;
import com.flagkit.domain.Domain;
import com.flagkit.persistence.ConsoleStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class SecurityConfig {
    @Bean
    EnvironmentKeyFilter environmentKeyFilter(Domain.Tenancy tenancy, ConsoleStore console, ObjectMapper json) {
        return new EnvironmentKeyFilter(tenancy, console, json);
    }

    @Bean
    AdminTokenFilter adminTokenFilter(Tokens tokens) {
        return new AdminTokenFilter(tokens);
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            EnvironmentKeyFilter environmentKeyFilter,
            AdminTokenFilter adminTokenFilter
    ) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsSource()))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(request -> {
                            String uri = request.getRequestURI();
                            return uri.startsWith("/api/v1/auth")
                                    || uri.startsWith("/actuator")
                                    || uri.startsWith("/version")
                                    || uri.startsWith("/config");
                        }).permitAll()
                        .requestMatchers("/api/v1/flags", "/api/v1/identities", "/api/v1/environment-document", "/api/v1/analytics/**", "/api/v1/sse/**").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors.authenticationEntryPoint((request, response, exception) -> {
                    response.setStatus(401);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"error\":\"unauthorized\"}");
                }))
                .addFilterBefore(environmentKeyFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(adminTokenFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    private CorsConfigurationSource corsSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("*"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("*"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
