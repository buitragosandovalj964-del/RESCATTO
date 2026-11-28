package com.rescatto.impact;

import com.rescatto.business.Business;
import com.rescatto.business.BusinessRepository;
import com.rescatto.common.error.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Panel del negocio: indicadores reales de SU negocio (el id sale del token). */
@Service
@RequiredArgsConstructor
public class BusinessDashboardService {

    private static final ZoneId ZONE = ZoneId.of(ImpactQueryRepository.TIME_ZONE);
    private static final int MAX_DAYS = 90;

    private final ImpactQueryRepository queries;
    private final BusinessRepository businessRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public BusinessDashboardResponse dashboard(UUID ownerId, int requestedDays) {
        Business business = businessRepository.findByOwnerId(ownerId)
                .orElseThrow(() -> ApiException.notFound("Aún no has registrado tu negocio."));
        int days = Math.min(Math.max(requestedDays, 1), MAX_DAYS);

        LocalDate today = LocalDate.now(clock.withZone(ZONE));
        LocalDate firstDay = today.minusDays(days - 1L);
        Instant from = firstDay.atStartOfDay(ZONE).toInstant();
        Instant to = today.plusDays(1).atStartOfDay(ZONE).toInstant();
        UUID businessId = business.getId();

        ImpactQueryRepository.Totals totals = queries.totals(businessId, from, to);
        ImpactQueryRepository.ListingStateCounts states = queries.listingStates(businessId);

        return new BusinessDashboardResponse(days, from, to,
                new BusinessDashboardResponse.Listings(states.active(), states.soldOut(), states.draft()),
                new BusinessDashboardResponse.Units(totals.unitsPublished(), totals.unitsPickedUp(),
                        totals.unitsPending(), totals.unitsNoShow(), totals.unitsUnsold(),
                        totals.cancelledReservations(), scale(totals.estimatedKg(), 1),
                        new BusinessDashboardResponse.Finished(totals.unitsPublishedFinished(),
                                totals.unitsPickedUpInFinished(), totals.unitsNoShowInFinished(), totals.unitsUnsold())),
                new BusinessDashboardResponse.Money(scale(totals.revenue(), 2), scale(totals.recoveredValue(), 2)),
                utilizationPercent(totals),
                fillDays(firstDay, today, queries.daily(businessId, from, to)),
                queries.topProducts(businessId, from, to, 5).stream()
                        .map(item -> new BusinessDashboardResponse.Product(item.name(), item.unitsPickedUp(),
                                scale(item.revenue(), 2))).toList(),
                queries.byCategory(businessId, from, to).stream()
                        .map(item -> new BusinessDashboardResponse.Category(item.category(), item.unitsPickedUp())).toList());
    }

    /** Porcentaje con 1 decimal; nulo mientras no haya publicaciones finalizadas (evita mostrar un 0 engañoso). */
    static BigDecimal utilizationPercent(ImpactQueryRepository.Totals totals) {
        if (totals.unitsPublishedFinished() == 0) {
            return null;
        }
        return BigDecimal.valueOf(totals.unitsPickedUpInFinished() * 100.0 / totals.unitsPublishedFinished())
                .setScale(1, RoundingMode.HALF_UP);
    }

    /** Un punto por día del rango, con ceros donde no hubo actividad: el gráfico no "salta" días. */
    static List<BusinessDashboardResponse.Day> fillDays(LocalDate first, LocalDate last,
            List<ImpactQueryRepository.DailyPoint> points) {
        Map<LocalDate, ImpactQueryRepository.DailyPoint> byDay = new HashMap<>();
        points.forEach(point -> byDay.put(point.day(), point));
        List<BusinessDashboardResponse.Day> result = new ArrayList<>();
        for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
            ImpactQueryRepository.DailyPoint point = byDay.get(day);
            result.add(point == null
                    ? new BusinessDashboardResponse.Day(day, 0, 0, BigDecimal.ZERO.setScale(2))
                    : new BusinessDashboardResponse.Day(day, point.unitsPublished(), point.unitsPickedUp(),
                            scale(point.revenue(), 2)));
        }
        return result;
    }

    private static BigDecimal scale(BigDecimal value, int digits) {
        return value.setScale(digits, RoundingMode.HALF_UP);
    }
}
