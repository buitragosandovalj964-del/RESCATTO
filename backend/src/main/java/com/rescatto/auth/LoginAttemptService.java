package com.rescatto.auth;

import com.rescatto.common.config.SecurityProperties;
import com.rescatto.common.error.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Límite de intentos fallidos de login (por correo + IP), en memoria.
 * Tras N fallos seguidos se bloquea el par durante M minutos.
 * Limitación conocida: al ser memoria local, no se comparte entre instancias (el MVP corre en una).
 */
@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    private static final int CLEANUP_THRESHOLD = 1000;

    private final SecurityProperties properties;
    private final Clock clock;
    private final ConcurrentHashMap<String, Attempts> attemptsByKey = new ConcurrentHashMap<>();

    public static String key(String email, String ip) {
        return email + "|" + ip;
    }

    /** Lanza 429 si la clave está bloqueada. */
    public void assertNotLocked(String key) {
        Attempts attempts = attemptsByKey.get(key);
        if (attempts != null && attempts.lockedUntil != null && attempts.lockedUntil.isAfter(clock.instant())) {
            throw ApiException.tooManyRequests(
                    "Demasiados intentos fallidos. Espera unos minutos antes de intentarlo de nuevo.");
        }
    }

    public void recordFailure(String key) {
        Instant now = clock.instant();
        if (attemptsByKey.size() > CLEANUP_THRESHOLD) {
            attemptsByKey.values().removeIf(attempts -> attempts.isStale(now));
        }
        attemptsByKey.compute(key, (ignored, previous) -> {
            Attempts attempts = (previous == null || previous.isStale(now)) ? new Attempts() : previous;
            attempts.failures++;
            if (attempts.failures >= properties.loginMaxAttempts()) {
                attempts.lockedUntil = now.plus(Duration.ofMinutes(properties.loginLockMinutes()));
                attempts.failures = 0;
            }
            attempts.lastFailure = now;
            return attempts;
        });
    }

    public void reset(String key) {
        attemptsByKey.remove(key);
    }

    private final class Attempts {
        private int failures;
        private Instant lastFailure;
        private Instant lockedUntil;

        /** Sin bloqueo vigente y sin fallos recientes: se puede olvidar. */
        private boolean isStale(Instant now) {
            Duration window = Duration.ofMinutes(properties.loginLockMinutes());
            boolean lockExpired = lockedUntil == null || !lockedUntil.isAfter(now);
            boolean oldFailures = lastFailure == null || lastFailure.plus(window).isBefore(now);
            return lockExpired && oldFailures;
        }
    }
}
