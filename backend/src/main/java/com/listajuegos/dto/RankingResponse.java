package com.listajuegos.dto;

public record RankingResponse(Long id, String listName, Integer position, Long gameId, Long catalogGameId,
                              String gameName, String coverUrl, Integer personalRating) {
}
