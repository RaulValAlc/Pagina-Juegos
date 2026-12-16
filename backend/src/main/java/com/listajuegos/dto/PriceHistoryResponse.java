package com.listajuegos.dto;

import com.listajuegos.enums.PriceSource;
import com.listajuegos.enums.StoreType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record PriceHistoryResponse(
        Long catalogGameId,
        String currency,
        String range,
        List<StoreSeries> stores,
        Stats stats
) {
    public record StoreSeries(String storeKey, String storeName, StoreType storeType, List<Point> points) {
    }

    public record Point(OffsetDateTime t, BigDecimal price, BigDecimal regularPrice, Integer discountPercent,
                        PriceSource source) {
    }

    /**
     * period*: estadísticas del intervalo y tiendas visibles (incluye historial importado).
     * recorded*: historial registrado por la aplicación desde que se empezó a seguir el juego.
     */
    public record Stats(
            BigDecimal currentLowest,
            String currentLowestStore,
            BigDecimal recordedLow,
            OffsetDateTime recordedLowAt,
            BigDecimal recordedHigh,
            BigDecimal recordedAverage,
            OffsetDateTime recordedSince,
            BigDecimal diffFromRecordedLow,
            BigDecimal globalLow,
            String globalLowSource,
            BigDecimal periodLow,
            BigDecimal periodHigh,
            BigDecimal periodAverage,
            OffsetDateTime lastRecordedAt
    ) {
    }
}
