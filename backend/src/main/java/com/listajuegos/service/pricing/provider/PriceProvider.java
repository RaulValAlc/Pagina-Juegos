package com.listajuegos.service.pricing.provider;

import com.listajuegos.entity.CatalogGame;

/**
 * Fuente de precios. Para añadir una tienda nueva basta con implementar esta interfaz
 * y registrarla como bean de Spring: el servicio de precios la descubre automáticamente.
 * Las implementaciones no deben acceder a la base de datos: solo consultan la fuente externa.
 */
public interface PriceProvider {

    /** Identificador estable del proveedor (se guarda en price_offers.provider). */
    String key();

    String displayName();

    /** false si falta configuración (por ejemplo, la clave de API). */
    boolean isEnabled();

    /** Mensaje para el usuario cuando el proveedor está deshabilitado. */
    String disabledReason();

    ProviderResult fetch(CatalogGame game);
}
