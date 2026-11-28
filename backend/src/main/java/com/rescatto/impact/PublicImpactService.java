package com.rescatto.impact;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PublicImpactService {

    static final String FORMULA = "kilos estimados = Σ (unidades recogidas × kilos por unidad de su categoría)";
    static final String LIMITATIONS = "Los factores por categoría son supuestos de RESCATTO, no mediciones: una «unidad» puede ser "
            + "una porción, una pieza o una bolsa, y su peso real varía. Por eso los kilos se muestran siempre como una estimación. "
            + "Además, RESCATTO no calcula equivalencias ambientales (CO₂, agua, etc.) porque no cuenta con una metodología "
            + "validada para hacerlo.";

    private static final int MAX_DAYS = 3650;

    private final PublicImpactQueryRepository queries;
    private final Clock clock;

    /** {@code days} nulo = desde siempre. */
    @Transactional(readOnly = true)
    public PublicImpactResponse impact(Integer days) {
        Integer window = days == null ? null : Math.min(Math.max(days, 1), MAX_DAYS);
        Instant now = clock.instant();
        Instant since = window == null ? null : now.minus(Duration.ofDays(window));

        PublicImpactQueryRepository.Totals totals = queries.totals(since);
        return new PublicImpactResponse(now, window,
                new PublicImpactResponse.Totals(totals.completedReservations(), totals.unitsRecovered(),
                        totals.estimatedKg().setScale(1, RoundingMode.HALF_UP), totals.listingsWithRescue(),
                        totals.participatingBusinesses(), totals.participatingOrganizations(),
                        queries.verifiedBusinesses()),
                queries.byZone(since).stream().map(zone -> new PublicImpactResponse.Zone(label(zone), zone.city(),
                        zone.neighborhood(), zone.unitsRecovered(), scale(zone.estimatedKg()), zone.businesses())).toList(),
                queries.byCategory(since).stream().map(category -> new PublicImpactResponse.Category(
                        category.category(), category.unitsRecovered(), scale(category.estimatedKg()))).toList(),
                new PublicImpactResponse.Methodology(queries.kgFactors().stream()
                        .map(factor -> new PublicImpactResponse.KgFactor(factor.category(), factor.kgPerUnit())).toList(),
                        FORMULA, LIMITATIONS));
    }

    static String label(PublicImpactQueryRepository.ZoneImpact zone) {
        return zone.neighborhood() == null || zone.neighborhood().isBlank()
                ? zone.city() : zone.neighborhood() + ", " + zone.city();
    }

    private static BigDecimal scale(BigDecimal value) {
        return value.setScale(1, RoundingMode.HALF_UP);
    }
}
