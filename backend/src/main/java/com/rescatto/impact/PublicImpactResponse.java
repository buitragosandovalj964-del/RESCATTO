package com.rescatto.impact;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Impacto público de la plataforma. Todo son agregados reales de la base de datos.
 * Los kilos son una ESTIMACIÓN: unidades × un factor por categoría que se publica en {@code methodology}.
 */
public record PublicImpactResponse(
        Instant generatedAt,
        /** Días de la ventana, o nulo si es desde el inicio de la plataforma. */
        Integer periodDays,
        Totals totals,
        List<Zone> byZone,
        List<Category> byCategory,
        Methodology methodology) {

    public record Totals(long completedReservations, long unitsRecovered, BigDecimal estimatedKg,
            long listingsWithRescue, long participatingBusinesses, long participatingOrganizations,
            long verifiedBusinesses) {
    }

    public record Zone(String label, String city, String neighborhood, long unitsRecovered, BigDecimal estimatedKg,
            long businesses) {
    }

    public record Category(String category, long unitsRecovered, BigDecimal estimatedKg) {
    }

    public record Methodology(List<KgFactor> kgFactors, String formula, String limitations) {
    }

    public record KgFactor(String category, BigDecimal kgPerUnit) {
    }
}
