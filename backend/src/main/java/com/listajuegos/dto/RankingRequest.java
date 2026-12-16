package com.listajuegos.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code gameId} es el id del juego en la biblioteca del usuario. */
public record RankingRequest(
        @NotBlank(message = "El nombre de la lista es obligatorio") @Size(max = 100) String listName,
        @NotNull(message = "Selecciona un juego") Long gameId,
        @Min(value = 1, message = "La posición mínima es 1") Integer position
) {
}
