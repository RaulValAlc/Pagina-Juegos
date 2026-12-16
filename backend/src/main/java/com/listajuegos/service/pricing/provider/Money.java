package com.listajuegos.service.pricing.provider;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Conversión segura de importes desde JSON a BigDecimal (nunca double). */
public final class Money {
    private Money() {
    }

    /** Importe en céntimos (entero) -> BigDecimal con 2 decimales. */
    public static BigDecimal fromMinorUnits(JsonNode node) {
        if (node == null || node.isNull() || !node.canConvertToLong()) {
            return null;
        }
        return BigDecimal.valueOf(node.asLong(), 2);
    }

    /** Importe decimal que puede venir como número o como texto ("12.34"). */
    public static BigDecimal fromDecimal(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }
        try {
            BigDecimal value = node.isNumber() ? node.decimalValue() : new BigDecimal(node.asText().trim());
            return value.setScale(2, RoundingMode.HALF_UP);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static Integer discountPercent(BigDecimal price, BigDecimal regular) {
        if (price == null || regular == null || regular.signum() <= 0 || price.compareTo(regular) >= 0) {
            return price != null && regular != null ? 0 : null;
        }
        return BigDecimal.ONE.subtract(price.divide(regular, 4, RoundingMode.HALF_UP))
                .multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue();
    }
}
