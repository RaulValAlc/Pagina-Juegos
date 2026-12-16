package com.listajuegos.dto;

import com.listajuegos.enums.GameStatus;
import jakarta.validation.constraints.*;

/**
 * Añadir un juego a la biblioteca. Lo habitual es indicar {@code rawgId} (resultado del buscador)
 * y los datos se completan automáticamente. Si RAWG no está disponible se puede indicar solo
 * {@code name} para un alta manual mínima.
 */
public record AddGameRequest(
        @Positive Integer rawgId,
        @Positive Long catalogGameId,
        @Size(max = 200, message = "El nombre es demasiado largo") String name,
        @Size(max = 100, message = "La plataforma es demasiado larga") String platform,
        @NotNull(message = "El estado es obligatorio") GameStatus status,
        @Min(value = 1, message = "La puntuación mínima es 1") @Max(value = 5, message = "La puntuación máxima es 5") Integer personalRating
) {
    @AssertTrue(message = "Selecciona un juego del buscador o indica su nombre")
    public boolean isIdentified() {
        return rawgId != null || catalogGameId != null || (name != null && !name.isBlank());
    }
}
