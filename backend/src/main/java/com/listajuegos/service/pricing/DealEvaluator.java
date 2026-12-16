package com.listajuegos.service.pricing;

import com.listajuegos.enums.DealStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Clasifica el mejor precio actual frente al mínimo registrado por la aplicación.
 * Verde (AT_LOW): en el mínimo registrado. Azul (NEW_LOW): mínimo registrado nuevo (últimas 48 h).
 * Naranja (NEAR_LOW): hasta un 10 % por encima. Rojo (ABOVE_LOW): más de un 10 % por encima.
 */
public final class DealEvaluator {

    static final BigDecimal NEAR_THRESHOLD = new BigDecimal("1.10");
    static final Duration NEW_LOW_WINDOW = Duration.ofHours(48);
    static final Duration MIN_HISTORY = Duration.ofHours(24);

    private DealEvaluator() {
    }

    public static DealStatus evaluate(BigDecimal current, RecordedStats stats, LocalDateTime now) {
        if (current == null) {
            return DealStatus.NO_PRICE;
        }
        if (stats == null || stats.min() == null) {
            return DealStatus.NO_HISTORY;
        }
        boolean shortHistory = stats.firstAt() != null && stats.firstAt().isAfter(now.minus(MIN_HISTORY));
        if (stats.prevMin() == null && shortHistory) {
            return DealStatus.NO_HISTORY;
        }
        if (current.compareTo(stats.min()) <= 0) {
            boolean recentlySet = stats.minAt() != null && stats.minAt().isAfter(now.minus(NEW_LOW_WINDOW));
            return stats.prevMin() != null && recentlySet ? DealStatus.NEW_LOW : DealStatus.AT_LOW;
        }
        if (stats.min().signum() == 0) {
            return DealStatus.ABOVE_LOW;
        }
        BigDecimal ratio = current.divide(stats.min(), 4, RoundingMode.HALF_UP);
        return ratio.compareTo(NEAR_THRESHOLD) <= 0 ? DealStatus.NEAR_LOW : DealStatus.ABOVE_LOW;
    }

    /** Diferencia porcentual (redondeada) del precio actual respecto al mínimo. */
    public static Integer diffPercent(BigDecimal current, BigDecimal low) {
        if (current == null || low == null || low.signum() <= 0) {
            return null;
        }
        return current.subtract(low).multiply(BigDecimal.valueOf(100))
                .divide(low, 0, RoundingMode.HALF_UP).intValue();
    }
}
