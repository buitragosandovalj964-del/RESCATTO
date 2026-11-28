package com.rescatto.notification;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Canal interno: guarda la notificación para mostrarla en el centro de notificaciones de la app. */
@Component
@RequiredArgsConstructor
class InternalNotificationChannel implements NotificationChannel {

    private final NotificationRepository notificationRepository;

    @Override
    public void deliver(NotificationMessage message) {
        Notification notification = new Notification();
        notification.setUserId(message.userId());
        notification.setType(message.type());
        notification.setTitle(message.title());
        notification.setMessage(message.message());
        notification.setReservationId(message.reservationId());
        notification.setListingId(message.listingId());
        notificationRepository.save(notification);
    }
}
