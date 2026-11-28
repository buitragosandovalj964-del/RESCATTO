package com.rescatto.reservation;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estados de una reserva.
 *
 * <pre>
 * CONFIRMED ──recoge──▶ PICKED_UP
 *     │
 *     ├──cancela (a tiempo)──▶ CANCELLED
 *     └──vence la ventana────▶ EXPIRED   (cuenta como inasistencia)
 * </pre>
 * La reserva nace CONFIRMED (inmediata si hay disponibilidad). PENDING está reservado para un futuro
 * flujo con aprobación del negocio: el MVP no lo asigna.
 */
public enum ReservationStatus {
    PENDING, CONFIRMED, PICKED_UP, CANCELLED, EXPIRED;

    /** Estados que cuentan para el límite de reservas activas de un cliente. */
    public static final Set<ReservationStatus> ACTIVE = EnumSet.of(PENDING, CONFIRMED);

    public boolean isActive() {
        return ACTIVE.contains(this);
    }
}
