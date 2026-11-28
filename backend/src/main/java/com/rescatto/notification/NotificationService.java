package com.rescatto.notification;

import com.rescatto.common.error.ApiException;
import com.rescatto.common.web.PageResponse;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fachada de notificaciones. Los demás módulos llaman a {@link #notify}; el servicio reparte el mensaje
 * entre todos los canales registrados. Se ejecuta dentro de la transacción del llamador: si la acción
 * de negocio se revierte, la notificación también (nunca se avisa de algo que no ocurrió).
 */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final int MAX_PAGE_SIZE = 50;

    private final List<NotificationChannel> channels;
    private final NotificationRepository notificationRepository;
    private final Clock clock;

    public void send(UUID userId, NotificationType type, String title, String message,
            UUID reservationId, UUID listingId) {
        NotificationMessage notification = new NotificationMessage(userId, type, title, message,
                reservationId, listingId);
        channels.forEach(channel -> channel.deliver(notification));
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(UUID userId, boolean unreadOnly, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        Page<Notification> result = unreadOnly
                ? notificationRepository.findUnreadByUser(userId, pageRequest)
                : notificationRepository.findByUser(userId, pageRequest);
        return PageResponse.from(result.map(NotificationResponse::from));
    }

    @Transactional(readOnly = true)
    public long unreadCount(UUID userId) {
        return notificationRepository.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public NotificationResponse markRead(UUID userId, UUID notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> ApiException.notFound("Notificación no encontrada."));
        if (notification.getReadAt() == null) {
            notification.setReadAt(clock.instant());
        }
        return NotificationResponse.from(notification);
    }

    @Transactional
    public int markAllRead(UUID userId) {
        return notificationRepository.markAllRead(userId, clock.instant());
    }
}
