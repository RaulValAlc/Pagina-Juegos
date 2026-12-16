package com.listajuegos.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record UpdateWishlistRequest(
        @Size(max = 100, message = "La plataforma es demasiado larga") String platform,
        @DecimalMin(value = "0.0", message = "El precio objetivo no puede ser negativo")
        @Digits(integer = 6, fraction = 2, message = "Precio objetivo no válido") BigDecimal targetPrice
) {
}
