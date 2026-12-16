package com.listajuegos.dto;

import java.math.BigDecimal;
import java.util.List;

public record CatalogSearchResult(
        Integer rawgId,
        String name,
        String released,
        Integer year,
        String coverUrl,
        List<String> platforms,
        List<String> genres,
        BigDecimal rating,
        Integer metacritic,
        boolean inLibrary,
        boolean inWishlist
) {
}
