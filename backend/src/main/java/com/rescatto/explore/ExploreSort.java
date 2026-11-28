package com.rescatto.explore;

/**
 * Ordenamientos permitidos. Cada valor trae su fragmento SQL fijo: el cliente solo elige el nombre,
 * nunca envía SQL (lista blanca contra inyección).
 */
public enum ExploreSort {
    DISTANCE("t.distance_km ASC, t.pickup_deadline ASC, t.id"),
    DEADLINE("t.pickup_deadline ASC, t.id"),
    PRICE("t.rescue_price ASC, t.pickup_deadline ASC, t.id"),
    NEWEST("t.created_at DESC, t.id");

    private final String orderBy;

    ExploreSort(String orderBy) {
        this.orderBy = orderBy;
    }

    public String orderBy() {
        return orderBy;
    }
}
