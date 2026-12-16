package com.listajuegos.unit;

import com.listajuegos.enums.DealStatus;
import com.listajuegos.service.pricing.DealEvaluator;
import com.listajuegos.service.pricing.RecordedStats;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class DealEvaluatorTest {

    private final LocalDateTime now = LocalDateTime.of(2026, 6, 1, 12, 0);

    private RecordedStats stats(String min, LocalDateTime firstAt, LocalDateTime minAt, String prevMin) {
        return new RecordedStats(1L, new BigDecimal(min), new BigDecimal("60"), new BigDecimal("40"),
                firstAt, now, minAt, prevMin == null ? null : new BigDecimal(prevMin));
    }

    @Test
    void noPriceWhenThereIsNoOffer() {
        assertThat(DealEvaluator.evaluate(null, null, now)).isEqualTo(DealStatus.NO_PRICE);
    }

    @Test
    void noHistoryWithoutRecordedData() {
        assertThat(DealEvaluator.evaluate(new BigDecimal("10"), null, now)).isEqualTo(DealStatus.NO_HISTORY);
    }

    @Test
    void noHistoryWhenOnlyFirstFetchIsRecent() {
        var s = stats("10", now.minusHours(2), now.minusHours(2), null);
        assertThat(DealEvaluator.evaluate(new BigDecimal("10"), s, now)).isEqualTo(DealStatus.NO_HISTORY);
    }

    @Test
    void atLowWhenPriceIsStableForLongTime() {
        var s = stats("20", now.minusDays(30), now.minusDays(30), null);
        assertThat(DealEvaluator.evaluate(new BigDecimal("20"), s, now)).isEqualTo(DealStatus.AT_LOW);
    }

    @Test
    void newLowWhenMinimumWasSetRecentlyAndWasLowerThanBefore() {
        var s = stats("15", now.minusDays(30), now.minusHours(5), "20");
        assertThat(DealEvaluator.evaluate(new BigDecimal("15"), s, now)).isEqualTo(DealStatus.NEW_LOW);
    }

    @Test
    void atLowWhenNewMinimumIsOlderThan48h() {
        var s = stats("15", now.minusDays(30), now.minusDays(5), "20");
        assertThat(DealEvaluator.evaluate(new BigDecimal("15"), s, now)).isEqualTo(DealStatus.AT_LOW);
    }

    @Test
    void nearLowUpTo10PercentAbove() {
        var s = stats("20", now.minusDays(30), now.minusDays(20), null);
        assertThat(DealEvaluator.evaluate(new BigDecimal("22.00"), s, now)).isEqualTo(DealStatus.NEAR_LOW);
        assertThat(DealEvaluator.evaluate(new BigDecimal("22.01"), s, now)).isEqualTo(DealStatus.ABOVE_LOW);
    }

    @Test
    void diffPercent() {
        assertThat(DealEvaluator.diffPercent(new BigDecimal("30"), new BigDecimal("20"))).isEqualTo(50);
        assertThat(DealEvaluator.diffPercent(new BigDecimal("20"), null)).isNull();
    }
}
