package com.rescatto.listing;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estado de una publicación y su máquina de estados.
 *
 * <pre>
 *   DRAFT ──publica──▶ ACTIVE ◀──libera reserva──┐
 *     │  ▲                │                       │
 *     │  └──pausa (sin    ├──se agota─▶ SOLD_OUT ─┘
 *     │     reservas)─────┤
 *     ▼                   ▼ (desde ACTIVE o SOLD_OUT)
 *  CANCELLED        COMPLETED · EXPIRED · CANCELLED   (estados finales)
 * </pre>
 * El estado se DERIVA de la cantidad disponible (ACTIVE ⇄ SOLD_OUT), no de reservas individuales.
 */
public enum ListingStatus {
    DRAFT, ACTIVE, SOLD_OUT, COMPLETED, EXPIRED, CANCELLED;

    public Set<ListingStatus> allowedTargets() {
        return switch (this) {
            case DRAFT -> EnumSet.of(ACTIVE, CANCELLED);
            case ACTIVE -> EnumSet.of(DRAFT, SOLD_OUT, COMPLETED, EXPIRED, CANCELLED);
            case SOLD_OUT -> EnumSet.of(ACTIVE, COMPLETED, EXPIRED, CANCELLED);
            case COMPLETED, EXPIRED, CANCELLED -> EnumSet.noneOf(ListingStatus.class);
        };
    }

    public boolean canTransitionTo(ListingStatus target) {
        return allowedTargets().contains(target);
    }

    public boolean isFinal() {
        return allowedTargets().isEmpty();
    }

    /** ¿Admite reservas? Solo una publicación ACTIVE con cantidad disponible. */
    public boolean isReservable() {
        return this == ACTIVE;
    }
}
