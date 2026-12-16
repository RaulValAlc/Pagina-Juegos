package com.listajuegos.dto;

/** Estado de un proveedor de precios en la última consulta. */
public record ProviderStatus(String key, String name, boolean enabled, boolean ok, String message) {
}
