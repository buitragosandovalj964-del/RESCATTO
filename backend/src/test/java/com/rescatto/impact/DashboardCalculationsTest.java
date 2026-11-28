package com.rescatto.impact;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Cálculos puros del panel (porcentaje y relleno de días): sin Spring ni BD. */
class DashboardCalculationsTest {

    private static ImpactQueryRepository.Totals totals(long publishedFinished, long pickedInFinished) {
        return new ImpactQueryRepository.Totals(0, publishedFinished, 0, 0, pickedInFinished, 0, 0, 0, 0,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }

    @Test
    void utilizationIsPickedOverPublishedOfFinishedListingsWithOneDecimal() {
        assertThat(BusinessDashboardService.utilizationPercent(totals(14, 7))).isEqualByComparingTo("50.0");
        assertThat(BusinessDashboardService.utilizationPercent(totals(3, 1))).isEqualByComparingTo("33.3");
        assertThat(BusinessDashboardService.utilizationPercent(totals(8, 8))).isEqualByComparingTo("100.0");
        assertThat(BusinessDashboardService.utilizationPercent(totals(8, 0))).isEqualByComparingTo("0.0");
    }

    @Test
    void utilizationIsUnknownNotZeroWhenNothingHasFinishedYet() {
        assertThat(BusinessDashboardService.utilizationPercent(totals(0, 0))).isNull();
    }

    @Test
    void fillDaysCoversEveryDayInOrderWithZerosWhereThereIsNoData() {
        LocalDate first = LocalDate.of(2026, 6, 1);
        List<ImpactQueryRepository.DailyPoint> points = List.of(
                new ImpactQueryRepository.DailyPoint(LocalDate.of(2026, 6, 3), 10, 4, new BigDecimal("20000")));

        var days = BusinessDashboardService.fillDays(first, LocalDate.of(2026, 6, 5), points);

        assertThat(days).hasSize(5);
        assertThat(days.get(0).date()).isEqualTo(first);
        assertThat(days.get(2).unitsPickedUp()).isEqualTo(4);
        assertThat(days.get(2).revenue()).isEqualByComparingTo("20000");
        assertThat(days.get(1).unitsPublished()).isZero();
        assertThat(days.get(4).revenue()).isEqualByComparingTo("0");
    }

    @Test
    void fillDaysWithASingleDayReturnsOnePoint() {
        LocalDate day = LocalDate.of(2026, 6, 1);
        assertThat(BusinessDashboardService.fillDays(day, day, List.of())).hasSize(1);
    }
}
