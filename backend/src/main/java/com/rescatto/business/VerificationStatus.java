package com.rescatto.business;

import java.util.EnumSet;
import java.util.Set;

/**
 * Estado de verificación de un negocio y su máquina de estados.
 *
 * <pre>
 * PENDING ──verifica──▶ VERIFIED ──suspende──▶ SUSPENDED
 *    │  ▲                   ▲                      │
 *    │  └─ el dueño corrige │                      │
 *    ▼     y reenvía        └──────reactiva────────┘
 * REJECTED
 * </pre>
 * Solo un negocio VERIFIED puede publicar.
 */
public enum VerificationStatus {
    PENDING, VERIFIED, REJECTED, SUSPENDED;

    public Set<VerificationStatus> allowedTargets() {
        return switch (this) {
            case PENDING -> EnumSet.of(VERIFIED, REJECTED);
            case VERIFIED -> EnumSet.of(SUSPENDED);
            case REJECTED -> EnumSet.of(PENDING);
            case SUSPENDED -> EnumSet.of(VERIFIED);
        };
    }

    public boolean canTransitionTo(VerificationStatus target) {
        return allowedTargets().contains(target);
    }
}
