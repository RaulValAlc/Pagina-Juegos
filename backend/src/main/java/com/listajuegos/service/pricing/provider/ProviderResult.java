package com.listajuegos.service.pricing.provider;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado de consultar un proveedor.
 *
 * @param success       la consulta se completó (aunque no haya ofertas)
 * @param offers        ofertas actuales
 * @param globalLow     mínimo histórico global informado por el proveedor (opcional)
 * @param history       historial importado (opcional, solo proveedores que lo ofrecen)
 * @param itadId        identificador de IsThereAnyDeal resuelto (opcional)
 * @param message       explicación para el usuario (errores, motivo de omisión...)
 */
public record ProviderResult(boolean success, List<FetchedOffer> offers, GlobalLow globalLow,
                             List<HistoricalPrice> history, String itadId, String message) {

    public record GlobalLow(BigDecimal price, String currency, String source) {
    }

    public static ProviderResult ok(List<FetchedOffer> offers) {
        return new ProviderResult(true, offers, null, List.of(), null, null);
    }

    public static ProviderResult skipped(String message) {
        return new ProviderResult(true, List.of(), null, List.of(), null, message);
    }

    public static ProviderResult failed(String message) {
        return new ProviderResult(false, List.of(), null, List.of(), null, message);
    }
}
