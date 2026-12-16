package com.listajuegos.dto;

import java.util.List;

public record LibraryFiltersResponse(List<String> genres, List<String> platforms) {
}
