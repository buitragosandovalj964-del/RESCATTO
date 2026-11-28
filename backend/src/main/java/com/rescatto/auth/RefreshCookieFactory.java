package com.rescatto.auth;

import com.rescatto.common.config.SecurityProperties;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * Construye la cookie del refresh token: HttpOnly (JavaScript no la lee), SameSite=Strict
 * (no viaja en peticiones de otros sitios) y limitada a /api/auth (no se envía al resto de la API).
 */
@Component
@RequiredArgsConstructor
public class RefreshCookieFactory {

    public static final String COOKIE_NAME = "rescatto_refresh";
    private static final String COOKIE_PATH = "/api/auth";

    private final SecurityProperties properties;

    public ResponseCookie create(String refreshToken) {
        return base(refreshToken)
                .maxAge(Duration.ofDays(properties.refreshTokenDays()))
                .build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(Duration.ZERO).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(properties.cookieSecure())
                .sameSite("Strict")
                .path(COOKIE_PATH);
    }
}
