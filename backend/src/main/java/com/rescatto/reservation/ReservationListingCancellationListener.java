package com.rescatto.reservation;

import com.rescatto.listing.ListingCancelledEvent;
import com.rescatto.notification.NotificationService;
import com.rescatto.notification.NotificationType;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Cuando se cancela una publicación (por su negocio o por el admin), sus reservas por recoger se cancelan
 * y se avisa a cada cliente. Corre SÍNCRONO dentro de la misma transacción: o se cancela todo o nada.
 * El módulo de publicaciones no conoce a este módulo: solo publica el evento.
 */
@Component
@RequiredArgsConstructor
class ReservationListingCancellationListener {

    private final ReservationRepository reservationRepository;
    private final NotificationService notifications;
    private final Clock clock;

    @EventListener
    void onListingCancelled(ListingCancelledEvent event) {
        Instant now = clock.instant();
        for (Reservation reservation : reservationRepository.findByListingIdAndStatus(
                event.listingId(), ReservationStatus.CONFIRMED)) {
            reservation.setStatus(ReservationStatus.CANCELLED);
            reservation.setCancelledAt(now);
            reservation.setCancelReason(event.cancelledByAdmin()
                    ? "La publicación fue retirada por RESCATTO" : "El negocio canceló la publicación");
            notifications.send(reservation.getClient().getId(), NotificationType.LISTING_CANCELLED,
                    "Tu reserva fue cancelada",
                    "El " + (event.cancelledByAdmin() ? "equipo de RESCATTO retiró" : "negocio canceló")
                            + " la publicación de tu reserva. No se te cobra nada y no cuenta como inasistencia.",
                    reservation.getId(), event.listingId());
        }
    }
}
