package com.rescatto.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Parámetros de seguridad (prefijo rescatto.security). */
@ConfigurationProperties(prefix = "rescatto.security")
public record SecurityProperties(
        String jwtSecret,
        int accessTokenMinutes,
        int refreshTokenDays,
        boolean cookieSecure,
        int loginMaxAttempts,
        int loginLockMinutes) {

    public SecurityProperties {
        if (jwtSecret == null || jwtSecret.getBytes().length < 32) {
            throw new IllegalStateException(
                    "rescatto.security.jwt-secret debe tener al menos 32 caracteres (variable RESCATTO_JWT_SECRET).");
        }
    }
}
