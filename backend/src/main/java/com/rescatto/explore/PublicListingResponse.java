package com.rescatto.explore;

import com.rescatto.business.BusinessType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Publicación vista por cualquier visitante. Solo contiene lo necesario para decidir y reservar:
 * no expone el estado interno, el motivo de cancelación ni datos del dueño.
 */
public record PublicListingResponse(
        UUID id,
        String name,
        String description,
        String imageUrl,
        BigDecimal originalPrice,
        BigDecimal rescuePrice,
        boolean free,
        Integer discountPercent,
        int availableQuantity,
        Instant pickupStart,
        Instant pickupDeadline,
        String pickupConditions,
        String allergens,
        Category category,
        Business business,
        /** Distancia en km al punto de búsqueda; nulo si la búsqueda no trae ubicación. */
        Double distanceKm) {

    public record Category(Short id, String name) {
    }

    public record Business(UUID id, String name, BusinessType type, String address, String neighborhood,
            String city, BigDecimal latitude, BigDecimal longitude, String imageUrl) {
    }
}
