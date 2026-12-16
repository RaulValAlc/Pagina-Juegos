package com.listajuegos.service;

import com.listajuegos.enums.GameStatus;

import java.util.Set;

/** Filtros combinables de la biblioteca. Todos son opcionales. */
public record LibraryFilter(Set<GameStatus> statuses, String search, String genre, String platform,
                            Integer minRating, Boolean reviewed) {
}
