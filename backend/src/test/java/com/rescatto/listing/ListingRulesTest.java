package com.rescatto.listing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.rescatto.common.error.ApiException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Reglas de precios y de ventana de recogida: pruebas unitarias puras (sin Spring ni BD). */
class ListingRulesTest {

    private static final Instant NOW = Instant.parse("2026-06-01T12:00:00Z");

    private static BigDecimal price(String value) {
        return new BigDecimal(value);
    }

    private static int statusOf(Throwable error) {
        return ((ApiException) error).getStatus().value();
    }

    // ---------- Precios ----------

    @Test
    void freeListingResolvesToZeroPrice() {
        assertThat(ListingRules.resolveRescuePrice(true, null, null)).isEqualByComparingTo("0");
        assertThat(ListingRules.resolveRescuePrice(true, BigDecimal.ZERO, price("8000"))).isEqualByComparingTo("0");
    }

    @Test
    void freeListingCannotCarryAPrice() {
        assertThatThrownBy(() -> ListingRules.resolveRescuePrice(true, price("1000"), null))
                .isInstanceOf(ApiException.class).extracting(ListingRulesTest::statusOf).isEqualTo(400);
    }

    @Test
    void paidListingNeedsAPositivePrice() {
        assertThatThrownBy(() -> ListingRules.resolveRescuePrice(false, null, null)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ListingRules.resolveRescuePrice(false, BigDecimal.ZERO, null))
                .isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ListingRules.resolveRescuePrice(false, price("-5"), null))
                .isInstanceOf(ApiException.class);
        assertThat(ListingRules.resolveRescuePrice(false, price("4500"), null)).isEqualByComparingTo("4500");
    }

    @Test
    void originalPriceCannotBeLowerThanTheRescuePrice() {
        assertThatThrownBy(() -> ListingRules.resolveRescuePrice(false, price("5000"), price("4000")))
                .isInstanceOf(ApiException.class);
        assertThatCode(() -> ListingRules.resolveRescuePrice(false, price("5000"), price("5000")))
                .doesNotThrowAnyException();
    }

    @Test
    void moneyAllowsAtMostTwoDecimals() {
        assertThatThrownBy(() -> ListingRules.resolveRescuePrice(false, price("10.999"), null))
                .isInstanceOf(ApiException.class);
        assertThatCode(() -> ListingRules.resolveRescuePrice(false, price("10.99"), null)).doesNotThrowAnyException();
    }

    // ---------- Ventana de recogida ----------

    @Test
    void acceptsAValidWindow() {
        assertThatCode(() -> ListingRules.validatePickupWindow(
                NOW.plus(Duration.ofHours(1)), NOW.plus(Duration.ofHours(4)), NOW)).doesNotThrowAnyException();
    }

    @Test
    void deadlineMustBeAfterStart() {
        Instant start = NOW.plus(Duration.ofHours(2));
        assertThatThrownBy(() -> ListingRules.validatePickupWindow(start, start, NOW)).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> ListingRules.validatePickupWindow(start, start.minusSeconds(1), NOW))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void windowCannotExceedTwentyFourHours() {
        Instant start = NOW.plus(Duration.ofHours(1));
        assertThatThrownBy(() -> ListingRules.validatePickupWindow(start, start.plus(Duration.ofHours(25)), NOW))
                .isInstanceOf(ApiException.class);
        assertThatCode(() -> ListingRules.validatePickupWindow(start, start.plus(Duration.ofHours(24)), NOW))
                .doesNotThrowAnyException();
    }

    @Test
    void deadlineCannotBeInThePastNorMoreThanSevenDaysAhead() {
        assertThatThrownBy(() -> ListingRules.validatePickupWindow(
                NOW.minus(Duration.ofHours(3)), NOW.minus(Duration.ofHours(1)), NOW)).isInstanceOf(ApiException.class);

        Instant farStart = NOW.plus(Duration.ofDays(7));
        assertThatThrownBy(() -> ListingRules.validatePickupWindow(farStart, farStart.plus(Duration.ofHours(2)), NOW))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void startMayBeInThePastWhileTheDeadlineIsStillAhead() {
        assertThatCode(() -> ListingRules.validatePickupWindow(
                NOW.minus(Duration.ofHours(1)), NOW.plus(Duration.ofHours(2)), NOW)).doesNotThrowAnyException();
    }

    @Test
    void publishingNeedsAtLeastFifteenMinutesLeft() {
        assertThatThrownBy(() -> ListingRules.validateEnoughTimeToPublish(NOW.plus(Duration.ofMinutes(14)), NOW))
                .isInstanceOf(ApiException.class).extracting(ListingRulesTest::statusOf).isEqualTo(409);
        assertThatCode(() -> ListingRules.validateEnoughTimeToPublish(NOW.plus(Duration.ofMinutes(15)), NOW))
                .doesNotThrowAnyException();
    }
}
