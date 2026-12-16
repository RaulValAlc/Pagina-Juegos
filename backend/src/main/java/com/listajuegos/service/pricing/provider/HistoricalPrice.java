package com.listajuegos.service.pricing.provider;

import com.listajuegos.enums.StoreType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Punto de historial importado de un proveedor con datos históricos autorizados. */
public record HistoricalPrice(String storeKey, String storeName, StoreType storeType, BigDecimal price,
                              BigDecimal regularPrice, Integer discountPercent, String currency,
                              LocalDateTime recordedAt) {
}
