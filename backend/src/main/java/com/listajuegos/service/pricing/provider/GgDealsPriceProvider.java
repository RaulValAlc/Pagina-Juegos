package com.listajuegos.service.pricing.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.listajuegos.config.AppProperties;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.enums.StoreType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * GG.deals Prices API: {@code GET https://api.gg.deals/v1/prices/by-steam-app-id/?ids=&key=&region=}.
 * Devuelve, por App ID de Steam, el precio más bajo actual en tiendas oficiales (currentRetail) y en
 * marketplaces de claves (currentKeyshops), además de sus mínimos históricos. No desglosa por tienda,
 * así que el precio de marketplaces se muestra como "mejor precio en tiendas de claves" con enlace a GG.deals.
 * Límite del plan gratuito: 100 juegos/minuto y 1000/hora.
 */
@Component
public class GgDealsPriceProvider implements PriceProvider {

    private static final Logger log = LoggerFactory.getLogger(GgDealsPriceProvider.class);
    public static final String KEY = "ggdeals";

    private final AppProperties.Prices config;
    private final RestClient restClient;
    private final ProviderThrottle throttle = new ProviderThrottle(Duration.ofMillis(3700));

    public GgDealsPriceProvider(AppProperties props, RestClient.Builder externalRestClientBuilder) {
        this.config = props.prices();
        this.restClient = externalRestClientBuilder.clone().baseUrl("https://api.gg.deals").build();
    }

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String displayName() {
        return "GG.deals (marketplaces de claves)";
    }

    @Override
    public boolean isEnabled() {
        return config.ggdeals().configured();
    }

    @Override
    public String disabledReason() {
        return "Falta GGDEALS_API_KEY (se obtiene en gg.deals/api)";
    }

    @Override
    public ProviderResult fetch(CatalogGame game) {
        Integer appId = game.getSteamAppId();
        if (appId == null) {
            return ProviderResult.skipped("GG.deals necesita el App ID de Steam y este juego no lo tiene");
        }
        if (!throttle.acquire(Duration.ofSeconds(8))) {
            return ProviderResult.failed("Límite de peticiones de GG.deals alcanzado; se reintentará más tarde");
        }
        try {
            JsonNode root = restClient.get()
                    .uri(b -> b.path("/v1/prices/by-steam-app-id/")
                            .queryParam("ids", appId)
                            .queryParam("key", config.ggdeals().key())
                            .queryParam("region", config.ggdeals().region())
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            if (root == null || !root.path("success").asBoolean(false)) {
                return ProviderResult.failed("GG.deals devolvió una respuesta no válida");
            }
            JsonNode game_ = root.path("data").path(String.valueOf(appId));
            if (game_.isMissingNode() || game_.isNull()) {
                return ProviderResult.skipped("GG.deals no tiene este juego");
            }
            JsonNode prices = game_.path("prices");
            String currency = prices.path("currency").asText(config.currency());
            String url = game_.path("url").asText(null);
            String region = config.ggdeals().region().toUpperCase();

            List<FetchedOffer> offers = new ArrayList<>();
            var keyshops = Money.fromDecimal(prices.get("currentKeyshops"));
            if (keyshops != null) {
                offers.add(new FetchedOffer("ggdeals:keyshops", "Marketplaces de claves (mejor precio vía GG.deals)",
                        StoreType.KEYSHOP, keyshops, null, null, currency,
                        "Según vendedor (consultar en la tienda)", "Según vendedor", region,
                        "Los marketplaces pueden añadir comisiones de pago no incluidas en este precio",
                        Money.fromDecimal(prices.get("historicalKeyshops")), null, url));
            }
            // Si IsThereAnyDeal no está configurado, GG.deals aporta también el mejor precio oficial agregado.
            var retail = Money.fromDecimal(prices.get("currentRetail"));
            if (retail != null && !config.itad().configured()) {
                offers.add(new FetchedOffer("ggdeals:retail", "Tiendas oficiales (mejor precio vía GG.deals)",
                        StoreType.OFFICIAL, retail, null, null, currency, null, null, region, null,
                        Money.fromDecimal(prices.get("historicalRetail")), null, url));
            }
            ProviderResult.GlobalLow low = null;
            var histRetail = Money.fromDecimal(prices.get("historicalRetail"));
            if (histRetail != null && !config.itad().configured()) {
                low = new ProviderResult.GlobalLow(histRetail, currency, "GG.deals (tiendas oficiales)");
            }
            return new ProviderResult(true, offers, low, List.of(), null, null);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 429) {
                throttle.cooldown(ProviderThrottle.retryAfter(e.getResponseHeaders() == null ? null
                        : e.getResponseHeaders().getFirst("Retry-After")));
                return ProviderResult.failed("Límite de peticiones de GG.deals alcanzado");
            }
            log.warn("GG.deals respondió {}", e.getStatusCode().value());
            String hint = e.getStatusCode().value() == 400 || e.getStatusCode().value() == 401
                    || e.getStatusCode().value() == 403 ? " (revisa GGDEALS_API_KEY)" : "";
            return ProviderResult.failed("GG.deals devolvió un error HTTP " + e.getStatusCode().value() + hint);
        } catch (RestClientException e) {
            log.warn("Error consultando GG.deals: {}", e.getMessage());
            return ProviderResult.failed("No se ha podido contactar con GG.deals");
        }
    }
}
