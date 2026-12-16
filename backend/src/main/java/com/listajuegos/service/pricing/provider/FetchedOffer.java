package com.listajuegos.service.pricing.provider;

import com.listajuegos.enums.StoreType;

import java.math.BigDecimal;

/** Oferta normalizada devuelta por un proveedor. Los importes siempre en BigDecimal. */
public record FetchedOffer(
        String storeKey,
        String storeName,
        StoreType storeType,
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
        String url
) {
}
