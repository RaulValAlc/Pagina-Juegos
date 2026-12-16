package com.listajuegos.dto;

import com.listajuegos.enums.GameStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Juego de la biblioteca del usuario (datos del catálogo + datos personales). */
public record GameResponse(
        Long id,
        Long catalogGameId,
        Integer rawgId,
        String name,
        String coverUrl,
        LocalDate releaseDate,
        List<String> genres,
        BigDecimal globalRating,
        Integer metacritic,
        String platform,
        GameStatus status,
        Integer personalRating,
        Integer hoursPlayed,
        LocalDate startedOn,
        LocalDate finishedOn,
        ReviewResponse review,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
