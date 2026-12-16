package com.listajuegos.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CatalogGameResponse(
        Long id,
        Integer rawgId,
        String slug,
        String name,
        String description,
        String coverUrl,
        LocalDate releaseDate,
        BigDecimal rating,
        Integer metacritic,
        List<String> genres,
        List<String> developers,
        List<String> publishers,
        List<String> platforms,
        String website,
        Integer steamAppId
) {
}
