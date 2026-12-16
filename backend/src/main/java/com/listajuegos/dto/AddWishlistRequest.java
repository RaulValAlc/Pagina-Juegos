package com.listajuegos.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record AddWishlistRequest(
        @Positive Integer rawgId,
        @Positive Long catalogGameId,
        @Size(max = 200, message = "El nombre es demasiado largo") String name,
        @Size(max = 100, message = "La plataforma es demasiado larga") String platform,
        @DecimalMin(value = "0.0", message = "El precio objetivo no puede ser negativo")
        @Digits(integer = 6, fraction = 2, message = "Precio objetivo no válido") BigDecimal targetPrice
) {
    @AssertTrue(message = "Selecciona un juego del buscador o indica su nombre")
    public boolean isIdentified() {
        return rawgId != null || catalogGameId != null || (name != null && !name.isBlank());
    }
}
