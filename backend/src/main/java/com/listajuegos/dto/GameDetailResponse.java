package com.listajuegos.dto;

/** Página de detalle: datos globales del juego + los datos personales del usuario, si los tiene. */
public record GameDetailResponse(CatalogGameResponse game, GameResponse libraryEntry, WishlistItemResponse wishlistItem) {
}
