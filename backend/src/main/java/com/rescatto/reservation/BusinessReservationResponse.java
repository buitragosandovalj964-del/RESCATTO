package com.rescatto.reservation;

import com.rescatto.listing.FoodListing;
import com.rescatto.user.ClientType;
import com.rescatto.user.User;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Reserva vista por el NEGOCIO. No incluye el código de recogida ni el correo del cliente. */
public record BusinessReservationResponse(
        UUID id,
        ReservationStatus status,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice,
        Instant createdAt,
        Instant pickedUpAt,
        Instant cancelledAt,
        int codeAttemptsRemaining,
        ClientInfo client,
        ListingInfo listing) {

    public record ClientInfo(String name, String phone, boolean organization, String organizationName) {
    }

    public record ListingInfo(UUID id, String name, Instant pickupStart, Instant pickupDeadline) {
    }

    public static BusinessReservationResponse from(Reservation reservation, int maxCodeAttempts) {
        FoodListing listing = reservation.getListing();
        User client = reservation.getClient();
        return new BusinessReservationResponse(reservation.getId(), reservation.getStatus(),
                reservation.getQuantity(), reservation.getUnitPrice(), reservation.getTotalPrice(),
                reservation.getCreatedAt(), reservation.getPickedUpAt(), reservation.getCancelledAt(),
                Math.max(0, maxCodeAttempts - reservation.getCodeAttempts()),
                new ClientInfo(client.getFullName(), client.getPhone(),
                        client.getClientType() == ClientType.ORGANIZATION, client.getOrganizationName()),
                new ListingInfo(listing.getId(), listing.getName(), listing.getPickupStart(),
                        listing.getPickupDeadline()));
    }
}
