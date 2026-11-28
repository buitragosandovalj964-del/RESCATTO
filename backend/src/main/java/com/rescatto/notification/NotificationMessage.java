package com.rescatto.notification;

import java.util.UUID;

/** Mensaje a un usuario, independiente del canal por el que se entregue. */
public record NotificationMessage(UUID userId, NotificationType type, String title, String message,
        UUID reservationId, UUID listingId) {
}
