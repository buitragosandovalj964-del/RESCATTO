package com.rescatto.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Reglas configurables de las reservas (prefijo rescatto.reservation). Ver PRD: R6, R7 y R14. */
@ConfigurationProperties(prefix = "rescatto.reservation")
public record ReservationProperties(
        int maxQuantityPerReservation,
        int maxActivePerClient,
        int cancelMinutesBeforeStart,
        int pickupCodeMaxAttempts) {
}
