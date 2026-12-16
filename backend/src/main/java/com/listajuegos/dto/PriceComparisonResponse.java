package com.listajuegos.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record PriceComparisonResponse(
        Long catalogGameId,
        String country,
        String currency,
        List<OfferResponse> offers,
        PriceSummary summary,
        List<ProviderStatus> providers,
        OffsetDateTime updatedAt,
        boolean stale,
        String message
) {
}
