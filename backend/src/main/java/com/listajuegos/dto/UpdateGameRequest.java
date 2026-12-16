package com.listajuegos.dto;

import com.listajuegos.enums.GameStatus;
import jakarta.validation.constraints.*;

import java.time.LocalDate;

/** Datos personales editables de un juego de la biblioteca. */
public record UpdateGameRequest(
        @Size(max = 100, message = "La plataforma es demasiado larga") String platform,
        @NotNull(message = "El estado es obligatorio") GameStatus status,
        @Min(value = 1, message = "La puntuación mínima es 1") @Max(value = 5, message = "La puntuación máxima es 5") Integer personalRating,
        @Min(value = 0, message = "Las horas no pueden ser negativas") @Max(value = 100000, message = "Demasiadas horas") Integer hoursPlayed,
        @PastOrPresent(message = "La fecha de inicio no puede ser futura") LocalDate startedOn,
        @PastOrPresent(message = "La fecha de finalización no puede ser futura") LocalDate finishedOn
) {
    @AssertTrue(message = "La fecha de finalización no puede ser anterior a la de inicio")
    public boolean isDateRangeValid() {
        return startedOn == null || finishedOn == null || !finishedOn.isBefore(startedOn);
    }
}
