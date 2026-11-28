package com.rescatto.explore;

import com.rescatto.business.BusinessType;
import java.math.BigDecimal;
import java.time.Instant;

/** Filtros ya validados de una búsqueda pública. Los campos nulos significan "sin filtro". */
public record SearchCriteria(
        Double latitude,
        Double longitude,
        double radiusKm,
        String text,
        Short categoryId,
        Boolean free,
        BigDecimal maxPrice,
        BusinessType businessType,
        Instant pickupFrom,
        Instant pickupTo,
        ExploreSort sort,
        int page,
        int size) {

    public boolean hasLocation() {
        return latitude != null && longitude != null;
    }
}
