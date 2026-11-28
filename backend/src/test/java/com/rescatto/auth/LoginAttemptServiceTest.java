package com.rescatto.auth;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rescatto.common.config.SecurityProperties;
import com.rescatto.common.error.ApiException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Prueba unitaria pura: el bloqueo y su expiración se verifican con un reloj controlado. */
class LoginAttemptServiceTest {

    private MutableClock clock;
    private LoginAttemptService service;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(Instant.parse("2026-01-01T10:00:00Z"));
        SecurityProperties properties = new SecurityProperties(
                "una-clave-de-pruebas-de-al-menos-32-caracteres", 15, 7, false, 3, 15);
        service = new LoginAttemptService(properties, clock);
    }

    @Test
    void locksAfterTheConfiguredNumberOfFailures() {
        String key = LoginAttemptService.key("a@test.com", "1.1.1.1");

        service.recordFailure(key);
        service.recordFailure(key);
        assertThatCode(() -> service.assertNotLocked(key)).doesNotThrowAnyException();

        service.recordFailure(key);
        assertThatThrownBy(() -> service.assertNotLocked(key)).isInstanceOf(ApiException.class);
    }

    @Test
    void unlocksWhenTheLockTimeElapses() {
        String key = LoginAttemptService.key("a@test.com", "1.1.1.1");
        for (int i = 0; i < 3; i++) {
            service.recordFailure(key);
        }

        clock.advance(Duration.ofMinutes(16));
        assertThatCode(() -> service.assertNotLocked(key)).doesNotThrowAnyException();
    }

    @Test
    void differentKeysDoNotAffectEachOther() {
        String attacker = LoginAttemptService.key("victima@test.com", "9.9.9.9");
        String victim = LoginAttemptService.key("victima@test.com", "2.2.2.2");
        for (int i = 0; i < 3; i++) {
            service.recordFailure(attacker);
        }

        assertThatCode(() -> service.assertNotLocked(victim)).doesNotThrowAnyException();
    }

    @Test
    void resetClearsTheFailures() {
        String key = LoginAttemptService.key("a@test.com", "1.1.1.1");
        service.recordFailure(key);
        service.recordFailure(key);
        service.reset(key);
        service.recordFailure(key);
        service.recordFailure(key);

        assertThatCode(() -> service.assertNotLocked(key)).doesNotThrowAnyException();
    }

    /** Reloj de pruebas que se puede adelantar. */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
