package com.rescatto.notification;

public enum NotificationType {
    /** Para el cliente: su reserva quedó confirmada (con código). */
    RESERVATION_CONFIRMED,
    /** Para el negocio: alguien reservó. */
    RESERVATION_RECEIVED,
    RESERVATION_CANCELLED,
    /** Para el cliente: no recogió a tiempo (suma una inasistencia). */
    RESERVATION_EXPIRED,
    PICKUP_COMPLETED,
    LISTING_CANCELLED,
    /** Para el negocio: su publicación terminó (completada o vencida). */
    LISTING_FINISHED,
    BUSINESS_VERIFIED,
    BUSINESS_REJECTED,
    BUSINESS_SUSPENDED,
    BUSINESS_REACTIVATED,
    RESTRICTION_APPLIED
}
