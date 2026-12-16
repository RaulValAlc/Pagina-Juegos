package com.listajuegos.dto;

import com.listajuegos.enums.DealStatus;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Resumen de precio de un juego.
 * recorded*: calculado a partir del historial registrado por ListaJuegos (fuente APP).
 * globalLow*: mínimo histórico global informado por un proveedor externo (IsThereAnyDeal/GG.deals).
 */
public record PriceSummary(
        String currency,
        OfferResponse bestOffer,
        OfferResponse bestOfficialOffer,
        BigDecimal recordedLow,
        OffsetDateTime recordedLowAt,
        BigDecimal recordedHigh,
        BigDecimal recordedAverage,
        OffsetDateTime recordedSince,
        BigDecimal diffFromRecordedLow,
        Integer diffFromRecordedLowPercent,
        BigDecimal globalLow,
        String globalLowSource,
        DealStatus dealStatus,
        OffsetDateTime pricesUpdatedAt
) {
}
