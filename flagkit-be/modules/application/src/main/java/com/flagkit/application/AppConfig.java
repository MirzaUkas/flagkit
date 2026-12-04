package com.flagkit.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AppConfig {
    @Bean
    Tokens tokens(@Value("${flagkit.token-secret:dev-secret-change-me}") String secret) {
        return new Tokens(secret);
    }
}
