package com.flagkit.application;

import com.flagkit.domain.ApiException;
import com.flagkit.domain.Domain;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuthService {
    private final Domain.Users users;
    private final Tokens tokens;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthService(Domain.Users users, Tokens tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    public Session register(String email, String password) {
        if (email == null || !email.contains("@") || password == null || password.length() < 8) {
            throw ApiException.bad("email and password of at least 8 characters are required");
        }
        if (users.emailExists(email)) {
            throw ApiException.bad("email already registered");
        }
        String id = UUID.randomUUID().toString();
        users.saveUser(new Domain.UserAccount(id, email, encoder.encode(password)));
        return new Session(tokens.issue(id), id);
    }

    public Session login(String email, String password) {
        Domain.UserAccount user = users.findUserByEmail(email).orElseThrow(() -> ApiException.unauthorized("unauthorized"));
        if (password == null || !encoder.matches(password, user.passwordHash())) {
            throw ApiException.unauthorized("unauthorized");
        }
        return new Session(tokens.issue(user.id()), user.id());
    }

    public record Session(String token, String userId) {
    }
}
