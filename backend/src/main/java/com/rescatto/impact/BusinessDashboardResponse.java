package com.rescatto.impact;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Panel del negocio. Todas las cifras salen de la base de datos; ver las definiciones en el PRD (R19). */
public record BusinessDashboardResponse(
        int periodDays,
        Instant from,
        Instant to,
        /** Estado actual (no depende del período). */
        Listings listings,
        Units units,
        Money money,
        /** Recogidas / publicadas, solo de publicaciones ya finalizadas. Nulo si aún no hay ninguna. */
        BigDecimal utilizationPercent,
        List<Day> daily,
        List<Product> topProducts,
        List<Category> byCategory) {

    public record Listings(long active, long soldOut, long draft) {
    }

    /**
     * Unidades de las publicaciones del período. Para las ya finalizadas se cumple:
     * published = pickedUp + noShow + unsold.
     */
    public record Units(long published, long pickedUp, long pendingPickup, long noShow, long unsold,
            long cancelledReservations, BigDecimal estimatedKg, Finished finished) {
    }

    /**
     * Solo publicaciones ya finalizadas (COMPLETED o EXPIRED). Aquí SIEMPRE se cumple
     * {@code published = pickedUp + noShow + unsold}: es la base del desglose y del porcentaje de aprovechamiento.
     */
    public record Finished(long published, long pickedUp, long noShow, long unsold) {
    }

    /** {@code revenue}: lo cobrado por reservas recogidas. {@code recoveredValue}: lo rescatado a precio original. */
    public record Money(BigDecimal revenue, BigDecimal recoveredValue) {
    }

    public record Day(LocalDate date, long unitsPublished, long unitsPickedUp, BigDecimal revenue) {
    }

    public record Product(String name, long unitsPickedUp, BigDecimal revenue) {
    }

    public record Category(String category, long unitsPickedUp) {
    }
}
