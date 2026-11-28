package com.rescatto.listing;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/** Vista de una publicación para su dueño y para el admin. */
public record ListingResponse(
        UUID id,
        UUID businessId,
        Short categoryId,
        String categoryName,
        String name,
        String description,
        String imageUrl,
        BigDecimal originalPrice,
        BigDecimal rescuePrice,
        boolean free,
        int totalQuantity,
        int availableQuantity,
        int reservedQuantity,
        Instant pickupStart,
        Instant pickupDeadline,
        String pickupConditions,
        String allergens,
        ListingStatus status,
        String cancelReason,
        Instant createdAt) {

    public static ListingResponse from(FoodListing listing) {
        return new ListingResponse(listing.getId(), listing.getBusiness().getId(), listing.getCategory().getId(),
                listing.getCategory().getName(), listing.getName(), listing.getDescription(), listing.getImageUrl(),
                listing.getOriginalPrice(), listing.getRescuePrice(), listing.isFree(), listing.getTotalQuantity(),
                listing.getAvailableQuantity(), listing.reservedQuantity(), listing.getPickupStart(),
                listing.getPickupDeadline(), listing.getPickupConditions(), listing.getAllergens(),
                listing.getStatus(), listing.getCancelReason(), listing.getCreatedAt());
    }
}
