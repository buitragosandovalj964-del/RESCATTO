package com.rescatto.reservation;

import com.rescatto.listing.FoodListing;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Reserva vista por SU cliente: incluye el código de recogida. El negocio nunca recibe el código
 * (si lo viera en su listado, validarlo no demostraría que el cliente está presente).
 */
public record ClientReservationResponse(
        UUID id,
        ReservationStatus status,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice,
        String pickupCode,
        Instant createdAt,
        Instant pickedUpAt,
        Instant cancelledAt,
        String cancelReason,
        /** Último instante para cancelar (R7); nulo si la reserva ya no está activa. */
        Instant cancellableUntil,
        ListingInfo listing) {

    public record ListingInfo(UUID id, String name, String imageUrl, boolean free, Instant pickupStart,
            Instant pickupDeadline, String pickupConditions, BusinessInfo business) {
    }

    public record BusinessInfo(UUID id, String name, String address, String neighborhood, String city,
            BigDecimal latitude, BigDecimal longitude, String phone) {
    }

    public static ClientReservationResponse from(Reservation reservation, int cancelMinutesBeforeStart) {
        FoodListing listing = reservation.getListing();
        var business = listing.getBusiness();
        Instant cancellableUntil = reservation.getStatus() == ReservationStatus.CONFIRMED
                ? ReservationRules.cancelDeadline(listing.getPickupStart(), cancelMinutesBeforeStart) : null;
        return new ClientReservationResponse(reservation.getId(), reservation.getStatus(), reservation.getQuantity(),
                reservation.getUnitPrice(), reservation.getTotalPrice(), reservation.getPickupCode(),
                reservation.getCreatedAt(), reservation.getPickedUpAt(), reservation.getCancelledAt(),
                reservation.getCancelReason(), cancellableUntil,
                new ListingInfo(listing.getId(), listing.getName(), listing.getImageUrl(), listing.isFree(),
                        listing.getPickupStart(), listing.getPickupDeadline(), listing.getPickupConditions(),
                        new BusinessInfo(business.getId(), business.getName(), business.getAddress(),
                                business.getNeighborhood(), business.getCity(), business.getLatitude(),
                                business.getLongitude(), business.getPhone())));
    }
}
