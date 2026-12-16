package com.listajuegos.enums;

/** Clasificación del precio actual respecto al mínimo registrado por la aplicación. */
public enum DealStatus {
    /** Precio actual igual o inferior al mínimo registrado (verde). */
    AT_LOW,
    /** Se ha registrado un nuevo mínimo en las últimas 48 horas (azul). */
    NEW_LOW,
    /** Hasta un 10 % por encima del mínimo registrado (naranja). */
    NEAR_LOW,
    /** Más de un 10 % por encima del mínimo registrado (rojo). */
    ABOVE_LOW,
    /** Hay precio actual pero todavía no hay historial suficiente. */
    NO_HISTORY,
    /** No hay ninguna oferta disponible. */
    NO_PRICE,
    /** La plataforma elegida no es comparable con las tiendas integradas (solo PC). */
    UNSUPPORTED_PLATFORM
}
