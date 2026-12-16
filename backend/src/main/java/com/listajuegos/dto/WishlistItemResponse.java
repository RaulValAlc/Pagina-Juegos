package com.listajuegos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record WishlistItemResponse(
        Long id,
        Long catalogGameId,
        Integer rawgId,
        String name,
        String coverUrl,
        LocalDate releaseDate,
        String platform,
        BigDecimal targetPrice,
        boolean targetReached,
        boolean priceComparable,
        PriceSummary pricing,
        OffsetDateTime createdAt
) {
}
