package com.rescatto.reservation;

import java.time.Duration;
import java.time.Instant;

/** Reglas de tiempo de las reservas. Clase pura (sin Spring ni BD) para probarla de forma unitaria. */
public final class ReservationRules {

    private ReservationRules() {
    }

    /**
     * Último instante en que el cliente puede cancelar (R7): N minutos ANTES DEL INICIO de la ventana
     * de recogida, para que el negocio tenga tiempo de reasignar el producto.
     */
    public static Instant cancelDeadline(Instant pickupStart, int minutesBeforeStart) {
        return pickupStart.minus(Duration.ofMinutes(minutesBeforeStart));
    }

    /** ¿Puede cancelar ahora? Sí hasta el último instante, inclusive. */
    public static boolean canCancel(Instant now, Instant pickupStart, int minutesBeforeStart) {
        return !now.isAfter(cancelDeadline(pickupStart, minutesBeforeStart));
    }
}
