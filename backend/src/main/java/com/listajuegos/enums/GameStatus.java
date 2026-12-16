package com.listajuegos.enums;

/** Estado de un juego en la biblioteca personal. */
public enum GameStatus {
    PLAYING,
    PLAYED,
    PENDING,
    WISHED,
    PURCHASED,
    ABANDONED;

    /** Estados en los que tiene sentido puntuar o reseñar un juego. */
    public boolean allowsReview() {
        return this == PLAYING || this == PLAYED || this == ABANDONED;
    }
}
