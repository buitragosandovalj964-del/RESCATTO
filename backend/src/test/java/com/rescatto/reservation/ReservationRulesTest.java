package com.rescatto.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** R7: cancelar hasta N minutos ANTES DEL INICIO de la ventana de recogida (no antes del fin). */
class ReservationRulesTest {

    private static final Instant START = Instant.parse("2026-06-01T18:00:00Z");

    @Test
    void deadlineIsNMinutesBeforeTheStartNotTheEnd() {
        assertThat(ReservationRules.cancelDeadline(START, 60)).isEqualTo(Instant.parse("2026-06-01T17:00:00Z"));
        assertThat(ReservationRules.cancelDeadline(START, 90)).isEqualTo(Instant.parse("2026-06-01T16:30:00Z"));
    }

    @Test
    void canCancelUpToTheExactDeadlineInclusive() {
        Instant deadline = ReservationRules.cancelDeadline(START, 60);
        assertThat(ReservationRules.canCancel(deadline.minusSeconds(1), START, 60)).isTrue();
        assertThat(ReservationRules.canCancel(deadline, START, 60)).isTrue();
        assertThat(ReservationRules.canCancel(deadline.plusSeconds(1), START, 60)).isFalse();
    }

    @Test
    void cannotCancelOnceThePickupWindowHasStarted() {
        assertThat(ReservationRules.canCancel(START.plus(Duration.ofMinutes(5)), START, 60)).isFalse();
    }

    @Test
    void theThresholdIsConfigurable() {
        Instant now = START.minus(Duration.ofMinutes(45));
        assertThat(ReservationRules.canCancel(now, START, 60)).isFalse();
        assertThat(ReservationRules.canCancel(now, START, 30)).isTrue();
    }
}
