package com.flagkit.application;

import com.flagkit.domain.ApiException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

public final class Tokens {
    private final String secret;

    public Tokens(String secret) {
        this.secret = secret;
    }

    public String issue(String userId) {
        return userId + "." + sign(userId);
    }

    public String parse(String token) {
        int split = token == null ? -1 : token.indexOf('.');
        if (split <= 0) {
            throw ApiException.unauthorized("unauthorized");
        }
        String userId = token.substring(0, split);
        String signature = token.substring(split + 1);
        if (!sign(userId).equals(signature)) {
            throw ApiException.unauthorized("unauthorized");
        }
        return userId;
    }

    private String sign(String userId) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(userId.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
