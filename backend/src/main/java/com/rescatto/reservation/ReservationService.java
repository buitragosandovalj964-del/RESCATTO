package com.rescatto.reservation;

import com.rescatto.common.config.ReservationProperties;
import com.rescatto.common.error.ApiException;
import com.rescatto.common.web.PageResponse;
import com.rescatto.listing.FoodListing;
import com.rescatto.listing.FoodListingRepository;
import com.rescatto.listing.ListingStatus;
import com.rescatto.notification.NotificationService;
import com.rescatto.notification.NotificationType;
import com.rescatto.user.ClientType;
import com.rescatto.user.NoShowRestrictionService;
import com.rescatto.user.Role;
import com.rescatto.user.User;
import com.rescatto.user.UserRepository;
import com.rescatto.user.UserStatus;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Casos de uso de reservas.
 *
 * <p><b>Consistencia.</b> Reservar descuenta el inventario con un UPDATE atómico condicionado
 * (ver {@link FoodListingRepository#reserveUnits}); no se lee y luego se escribe desde Java. Un CHECK en
 * la BD es la red de seguridad. <b>Orden global de bloqueos: usuario → publicación → reserva</b>, en todas
 * las operaciones, para que nunca se crucen y causen interbloqueos.
 *
 * <p><b>Identidad.</b> El actor llega siempre del token. Una reserva ajena responde 404.
 */
@Service
@RequiredArgsConstructor
public class ReservationService {

    private static final int MAX_PAGE_SIZE = 50;
    private static final String RESERVATION_NOT_FOUND = "Reserva no encontrada.";
    private static final Set<ReservationStatus> ACTIVE_STATUSES = ReservationStatus.ACTIVE;
    private static final Set<ReservationStatus> HISTORY_STATUSES =
            EnumSet.of(ReservationStatus.PICKED_UP, ReservationStatus.CANCELLED, ReservationStatus.EXPIRED);
    private static final DateTimeFormatter TIME_FORMAT =
            DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag("es-CO")).withZone(ZoneId.of("America/Bogota"));

    private final ReservationRepository reservationRepository;
    private final FoodListingRepository listingRepository;
    private final UserRepository userRepository;
    private final NoShowRestrictionService restrictionService;
    private final NotificationService notifications;
    private final PickupCodeGenerator codeGenerator;
    private final ReservationProperties properties;
    private final Clock clock;

    // ------------------------------------------------------------------ Cliente

    @Transactional
    public ClientReservationResponse reserve(UUID clientId, ReserveRequest request) {
        int quantity = request.quantity();
        if (quantity > properties.maxQuantityPerReservation()) {
            throw ApiException.badRequest("Puedes reservar máximo " + properties.maxQuantityPerReservation()
                    + " unidades por reserva.");
        }

        // 1) Bloqueo del cliente: serializa SUS reservas y hace exacto el límite de reservas activas.
        User client = userRepository.findByIdForUpdate(clientId)
                .orElseThrow(() -> ApiException.notFound("Usuario no encontrado."));
        if (client.getRole() != Role.CLIENT) {
            throw ApiException.forbidden("Solo los clientes pueden reservar.");
        }
        if (client.getStatus() == UserStatus.SUSPENDED) {
            throw ApiException.forbidden("Tu cuenta está suspendida.");
        }
        restrictionService.assertCanReserve(client);
        if (reservationRepository.countByClientIdAndStatusIn(clientId, ACTIVE_STATUSES)
                >= properties.maxActivePerClient()) {
            throw ApiException.conflict("Ya tienes " + properties.maxActivePerClient()
                    + " reservas activas. Recoge o cancela alguna para reservar otra.");
        }

        // 2) Descuento atómico de inventario. Si afecta 0 filas, no había disponibilidad suficiente.
        Instant now = clock.instant();
        if (listingRepository.reserveUnits(request.listingId(), quantity, now) == 0) {
            if (!listingRepository.existsById(request.listingId())) {
                throw ApiException.notFound("Publicación no encontrada.");
            }
            throw ApiException.conflict(
                    "Esta publicación ya no está disponible o no quedan unidades suficientes.");
        }

        // 3) Con el inventario ya descontado (y la fila de la publicación bloqueada por esta transacción),
        //    se lee el precio vigente y se valida la regla de organizaciones. Si falla, se revierte todo.
        FoodListing listing = listingRepository.findById(request.listingId()).orElseThrow();
        if (client.getClientType() == ClientType.ORGANIZATION && !listing.isFree()) {
            throw ApiException.forbidden("Las organizaciones solo pueden reservar publicaciones gratuitas.");
        }

        Reservation reservation = new Reservation();
        reservation.setListing(listing);
        reservation.setClient(client);
        reservation.setQuantity(quantity);
        reservation.setUnitPrice(listing.getRescuePrice());
        reservation.setTotalPrice(listing.getRescuePrice().multiply(BigDecimal.valueOf(quantity)));
        reservation.setPickupCode(codeGenerator.nextAvailable(reservationRepository::existsByPickupCode));
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservationRepository.saveAndFlush(reservation);

        notifications.send(clientId, NotificationType.RESERVATION_CONFIRMED, "Reserva confirmada",
                "Reservaste " + quantity + " × " + listing.getName() + " en " + listing.getBusiness().getName()
                        + ". Tu código de recogida es " + reservation.getPickupCode() + ". Recoge hasta las "
                        + TIME_FORMAT.format(listing.getPickupDeadline()) + ".",
                reservation.getId(), listing.getId());
        notifications.send(listing.getBusiness().getOwner().getId(), NotificationType.RESERVATION_RECEIVED,
                "Nueva reserva", client.getFullName() + " reservó " + quantity + " × " + listing.getName() + ".",
                reservation.getId(), listing.getId());

        return ClientReservationResponse.from(reservation, properties.cancelMinutesBeforeStart());
    }

    @Transactional(readOnly = true)
    public PageResponse<ClientReservationResponse> listMine(UUID clientId, boolean history, int page, int size) {
        Page<Reservation> result = reservationRepository.findOfClientByStatuses(clientId,
                history ? HISTORY_STATUSES : ACTIVE_STATUSES, pageRequest(page, size));
        return PageResponse.from(result.map(r -> ClientReservationResponse.from(r, properties.cancelMinutesBeforeStart())));
    }

    @Transactional(readOnly = true)
    public ClientReservationResponse getMine(UUID clientId, UUID reservationId) {
        return ClientReservationResponse.from(reservationRepository.findOfClient(reservationId, clientId)
                .orElseThrow(() -> ApiException.notFound(RESERVATION_NOT_FOUND)), properties.cancelMinutesBeforeStart());
    }

    /** R7: se cancela hasta N minutos antes del INICIO de la ventana; las unidades vuelven al inventario. */
    @Transactional
    public ClientReservationResponse cancelMine(UUID clientId, UUID reservationId) {
        UUID listingId = reservationRepository.findListingIdOfClientReservation(reservationId, clientId)
                .orElseThrow(() -> ApiException.notFound(RESERVATION_NOT_FOUND));
        FoodListing listing = listingRepository.findByIdForUpdate(listingId).orElseThrow();            // publicación
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId).orElseThrow(); // reserva

        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw ApiException.conflict("Esta reserva ya no se puede cancelar (estado: " + reservation.getStatus() + ").");
        }
        Instant now = clock.instant();
        if (!ReservationRules.canCancel(now, listing.getPickupStart(), properties.cancelMinutesBeforeStart())) {
            throw ApiException.conflict("Ya no puedes cancelar: faltan menos de " + properties.cancelMinutesBeforeStart()
                    + " minutos para el inicio de la recogida, y el negocio ya está preparando tu pedido.");
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setCancelledAt(now);
        reservation.setCancelReason("Cancelada por el cliente");
        ClientReservationResponse response = ClientReservationResponse.from(reservation, properties.cancelMinutesBeforeStart());
        UUID ownerId = listing.getBusiness().getOwner().getId();
        String listingName = listing.getName();
        int quantity = reservation.getQuantity();

        listingRepository.releaseUnits(listingId, quantity); // vuelve al inventario (y SOLD_OUT -> ACTIVE si aplica)
        notifications.send(ownerId, NotificationType.RESERVATION_CANCELLED, "Reserva cancelada",
                "Se canceló una reserva de " + quantity + " × " + listingName + ". Las unidades volvieron a estar disponibles.",
                reservationId, listingId);
        return response;
    }

    // ------------------------------------------------------------------ Negocio

    @Transactional(readOnly = true)
    public PageResponse<BusinessReservationResponse> listForBusiness(UUID ownerId, boolean history, int page, int size) {
        Page<Reservation> result = reservationRepository.findOfBusinessByStatuses(ownerId,
                history ? HISTORY_STATUSES : ACTIVE_STATUSES, pageRequest(page, size));
        return PageResponse.from(result.map(r -> BusinessReservationResponse.from(r, properties.pickupCodeMaxAttempts())));
    }

    /**
     * Confirma la entrega validando el código (R14). Cada intento fallido se guarda (por eso
     * {@code noRollbackFor}: sin eso, al lanzar el error se desharía el contador). Tras N fallos la
     * reserva se bloquea y no acepta más intentos, ni siquiera con el código correcto.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public BusinessReservationResponse confirmPickup(UUID ownerId, UUID reservationId, String typedCode) {
        UUID listingId = reservationRepository.findListingIdOfBusinessReservation(reservationId, ownerId)
                .orElseThrow(() -> ApiException.notFound(RESERVATION_NOT_FOUND));
        FoodListing listing = listingRepository.findByIdForUpdate(listingId).orElseThrow();
        Reservation reservation = reservationRepository.findByIdForUpdate(reservationId).orElseThrow();

        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw ApiException.conflict("Esta reserva no está pendiente de recoger (estado: " + reservation.getStatus() + ").");
        }
        int maxAttempts = properties.pickupCodeMaxAttempts();
        if (reservation.getCodeAttempts() >= maxAttempts) {
            throw ApiException.conflict("Esta reserva quedó bloqueada por demasiados códigos incorrectos. "
                    + "Contacta a soporte para resolverla.");
        }
        if (!codesMatch(PickupCodeGenerator.normalize(typedCode), reservation.getPickupCode())) {
            reservation.setCodeAttempts((short) (reservation.getCodeAttempts() + 1));
            int remaining = maxAttempts - reservation.getCodeAttempts();
            throw ApiException.badRequest(remaining > 0
                    ? "Código incorrecto. Te quedan " + remaining + (remaining == 1 ? " intento." : " intentos.")
                    : "Código incorrecto. La reserva quedó bloqueada por demasiados intentos.");
        }

        Instant now = clock.instant();
        reservation.setStatus(ReservationStatus.PICKED_UP);
        reservation.setPickedUpAt(now);
        reservationRepository.flush();

        // Si era la última reserva pendiente de una publicación agotada, la publicación se completa.
        if (listing.getStatus() == ListingStatus.SOLD_OUT && listing.getAvailableQuantity() == 0
                && !reservationRepository.existsByListingIdAndStatus(listingId, ReservationStatus.CONFIRMED)
                && !reservationRepository.existsByListingIdAndStatus(listingId, ReservationStatus.EXPIRED)) {
            listing.setStatus(ListingStatus.COMPLETED);
        }

        notifications.send(reservation.getClient().getId(), NotificationType.PICKUP_COMPLETED, "¡Recogida completada!",
                "Recogiste " + reservation.getQuantity() + " × " + listing.getName()
                        + ". Gracias por rescatar comida.", reservationId, listingId);
        return BusinessReservationResponse.from(reservation, maxAttempts);
    }

    // ------------------------------------------------------------------ Apoyos

    /** Comparación en tiempo constante: no filtra por el tiempo de respuesta cuántos caracteres acertó. */
    private static boolean codesMatch(String typed, String actual) {
        return MessageDigest.isEqual(typed.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
    }

    private static PageRequest pageRequest(int page, int size) {
        return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
    }
}
