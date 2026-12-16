package com.listajuegos.dto;

import com.listajuegos.enums.StoreType;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record OfferResponse(
        String storeKey,
        String storeName,
        StoreType storeType,
        String provider,
        BigDecimal price,
        BigDecimal regularPrice,
        Integer discountPercent,
        String currency,
        String activation,
        String edition,
        String region,
        String feesNote,
        BigDecimal storeLowPrice,
        String voucher,
        String url,
        OffsetDateTime fetchedAt
) {
}
