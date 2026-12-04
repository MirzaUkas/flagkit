package com.flagkit.security;

public final class FlagsPaths {
    private FlagsPaths() {
    }

    public static boolean matches(String path) {
        return "/api/v1/flags".equals(path)
                || "/api/v1/identities".equals(path)
                || "/api/v1/environment-document".equals(path)
                || path.startsWith("/api/v1/analytics/")
                || path.startsWith("/api/v1/sse/");
    }

    public static boolean isPublic(String path) {
        return path.startsWith("/api/v1/auth/") || path.startsWith("/actuator/");
    }
}
