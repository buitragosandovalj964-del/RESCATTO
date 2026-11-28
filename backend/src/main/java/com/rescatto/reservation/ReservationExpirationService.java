package com.rescatto.reservation;

import com.rescatto.listing.FoodListing;
import com.rescatto.listing.FoodListingRepository;
import com.rescatto.listing.ListingStatus;
import com.rescatto.notification.NotificationService;
import com.rescatto.notification.NotificationType;
import com.rescatto.user.NoShowRestrictionService;
import com.rescatto.user.User;
import com.rescatto.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Expiración automática (la fuente de verdad es el backend; n8n, si se integra, solo notificaría).
 *
 * <ol>
 *   <li>Reservas CONFIRMED cuya ventana terminó → EXPIRED + 1 inasistencia para el cliente (R8).</li>
 *   <li>Publicaciones ACTIVE/SOLD_OUT cuya ventana terminó y ya sin reservas por recoger → COMPLETED
 *       (todo se vendió y se recogió) o EXPIRED (sobraron unidades o hubo reservas sin recoger) (R3).</li>
 * </ol>
 * Cada elemento se procesa en SU propia transacción: un fallo no revierte los demás ni retiene bloqueos
 * largos. Es idempotente: se puede ejecutar varias veces o desde varias instancias sin duplicar efectos,
 * porque cada paso bloquea las filas y vuelve a comprobar el estado.
 */
@Slf4j
@Service
public class ReservationExpirationService {

    private static final int BATCH_SIZE = 100;

    private final ReservationRepository reservationRepository;
    private final FoodListingRepository listingRepository;
    private final UserRepository userRepository;
    private final NoShowRestrictionService restrictionService;
    private final NotificationService notifications;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public ReservationExpirationService(ReservationRepository reservationRepository,
            FoodListingRepository listingRepository, UserRepository userRepository,
            NoShowRestrictionService restrictionService, NotificationService notifications, Clock clock,
            PlatformTransactionManager transactionManager) {
        this.reservationRepository = reservationRepository;
        this.listingRepository = listingRepository;
        this.userRepository = userRepository;
        this.restrictionService = restrictionService;
        this.notifications = notifications;
        this.clock = clock;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    /** Ejecuta ambos pasos en orden (primero reservas, después publicaciones). Devuelve cuántas cambió. */
    public int runOnce() {
        return expireDueReservations() + closeDueListings();
    }

    public int expireDueReservations() {
        Instant now = clock.instant();
        return processBatches(
                () -> reservationRepository.findDueToExpire(ReservationStatus.CONFIRMED, now, PageRequest.of(0, BATCH_SIZE)),
                id -> Boolean.TRUE.equals(transaction.execute(status -> expireReservation(id, now))));
    }

    public int closeDueListings() {
        Instant now = clock.instant();
        return processBatches(
                () -> listingRepository.findDueForClosing(EnumSet.of(ListingStatus.ACTIVE, ListingStatus.SOLD_OUT), now,
                        ReservationStatus.CONFIRMED, PageRequest.of(0, BATCH_SIZE)),
                id -> Boolean.TRUE.equals(transaction.execute(status -> closeListing(id, now))));
    }

    /** Repite lotes mientras haya trabajo; si un elemento falla, lo registra y sigue (sin bucle infinito). */
    private int processBatches(java.util.function.Supplier<List<UUID>> finder, Predicate<UUID> processor) {
        int changed = 0;
        for (int round = 0; round < 50; round++) {
            List<UUID> ids = finder.get();
            int changedInRound = 0;
            for (UUID id : ids) {
                try {
                    if (processor.test(id)) {
                        changedInRound++;
                    }
                } catch (RuntimeException exception) {
                    log.error("No se pudo procesar la expiración del elemento {}", id, exception);
                }
            }
            changed += changedInRound;
            if (ids.size() < BATCH_SIZE || changedInRound == 0) {
                break;
            }
        }
        return changed;
    }

    /** Orden de bloqueos: usuario → publicación → reserva. */
    boolean expireReservation(UUID reservationId, Instant now) {
        Reservation peek = reservationRepository.findById(reservationId).orElse(null);
        if (peek == null) {
            return false;
        }
        UUID clientId = peek.getClient().getId();
        UUID listingId = peek.getListing().getId();

        User client = userRepository.findByIdForUpdate(clientId).orElseThrow();
        FoodListing listing = listingRepository.findByIdForUpdate(listingId).orElseThrow();
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId).orElseThrow();
        if (reservation.getStatus() != ReservationStatus.CONFIRMED || listing.getPickupDeadline().isAfter(now)) {
            return false; // otro proceso ya la resolvió, o aún no vence
        }

        reservation.setStatus(ReservationStatus.EXPIRED);
        Instant restrictedBefore = client.getRestrictedUntil();
        restrictionService.registerNoShow(clientId); // R8: suma inasistencia; al llegar al límite restringe

        notifications.send(clientId, NotificationType.RESERVATION_EXPIRED, "Tu reserva venció",
                "No recogiste " + reservation.getQuantity() + " × " + listing.getName()
                        + " a tiempo. Se registró una inasistencia.", reservationId, listingId);
        if (client.getRestrictedUntil() != null && !client.getRestrictedUntil().equals(restrictedBefore)) {
            notifications.send(clientId, NotificationType.RESTRICTION_APPLIED, "Reservas pausadas temporalmente",
                    "Acumulaste varias inasistencias, así que no podrás reservar hasta " + client.getRestrictedUntil()
                            + ". Si crees que es un error, contacta a soporte.", reservationId, listingId);
        }
        return true;
    }

    boolean closeListing(UUID listingId, Instant now) {
        FoodListing listing = listingRepository.findByIdForUpdate(listingId).orElse(null);
        if (listing == null
                || !EnumSet.of(ListingStatus.ACTIVE, ListingStatus.SOLD_OUT).contains(listing.getStatus())
                || listing.getPickupDeadline().isAfter(now)
                || reservationRepository.existsByListingIdAndStatus(listingId, ReservationStatus.CONFIRMED)) {
            return false;
        }
        boolean allSoldAndPicked = listing.getAvailableQuantity() == 0
                && !reservationRepository.existsByListingIdAndStatus(listingId, ReservationStatus.EXPIRED);
        listing.setStatus(allSoldAndPicked ? ListingStatus.COMPLETED : ListingStatus.EXPIRED);

        long picked = reservationRepository.sumQuantityByListingAndStatus(listingId, ReservationStatus.PICKED_UP);
        notifications.send(listing.getBusiness().getOwner().getId(), NotificationType.LISTING_FINISHED,
                allSoldAndPicked ? "Publicación completada" : "Publicación finalizada",
                "«" + listing.getName() + "» terminó: se recogieron " + picked + " de " + listing.getTotalQuantity()
                        + " unidades.", null, listingId);
        return true;
    }
}
