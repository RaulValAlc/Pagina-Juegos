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
import java.util.List;
import java.util.Locale;

/**
 * Precio oficial de Steam mediante el endpoint público del Steam Store
 * ({@code /api/appdetails?filters=price_overview}). No requiere clave. Los importes
 * llegan en céntimos ("initial" y "final"). Si el juego es gratuito no hay price_overview.
 */
@Component
public class SteamPriceProvider implements PriceProvider {

    private static final Logger log = LoggerFactory.getLogger(SteamPriceProvider.class);
    public static final String KEY = "steam";
    public static final String STORE_KEY = "steam";

    private final AppProperties.Prices config;
    private final RestClient restClient;
    // Endpoint no documentado oficialmente: se usa un ritmo conservador.
    private final ProviderThrottle throttle = new ProviderThrottle(Duration.ofMillis(1500));

    public SteamPriceProvider(AppProperties props, RestClient.Builder externalRestClientBuilder) {
        this.config = props.prices();
        this.restClient = externalRestClientBuilder.clone().baseUrl("https://store.steampowered.com").build();
    }

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String displayName() {
        return "Steam";
    }

    @Override
    public boolean isEnabled() {
        return config.steam().enabled();
    }

    @Override
    public String disabledReason() {
        return "Desactivado en la configuración (STEAM_PRICES_ENABLED=false)";
    }

    @Override
    public ProviderResult fetch(CatalogGame game) {
        Integer appId = game.getSteamAppId();
        if (appId == null) {
            return ProviderResult.skipped("No se ha encontrado este juego en Steam");
        }
        if (!throttle.acquire(Duration.ofSeconds(8))) {
            return ProviderResult.failed("Límite de peticiones a Steam alcanzado; se reintentará más tarde");
        }
        try {
            JsonNode root = restClient.get()
                    .uri(b -> b.path("/api/appdetails")
                            .queryParam("appids", appId)
                            .queryParam("cc", config.country().toLowerCase(Locale.ROOT))
                            .queryParam("filters", "price_overview")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            JsonNode app = root == null ? null : root.get(String.valueOf(appId));
            if (app == null || !app.path("success").asBoolean(false)) {
                return ProviderResult.skipped("Steam no ofrece este juego en la región " + config.country());
            }
            JsonNode overview = app.path("data").path("price_overview");
            if (overview.isMissingNode() || overview.isNull()) {
                return ProviderResult.skipped("Steam no muestra precio (puede ser gratuito o no estar a la venta)");
            }
            var price = Money.fromMinorUnits(overview.get("final"));
            var regular = Money.fromMinorUnits(overview.get("initial"));
            String currency = overview.path("currency").asText(config.currency());
            if (price == null) {
                return ProviderResult.skipped("Respuesta de Steam sin precio");
            }
            Integer discount = overview.has("discount_percent")
                    ? overview.get("discount_percent").asInt() : Money.discountPercent(price, regular);
            return ProviderResult.ok(List.of(new FetchedOffer(
                    STORE_KEY, "Steam", StoreType.OFFICIAL, price, regular, discount, currency,
                    "Steam", "Juego base", config.country(), null, null, null,
                    "https://store.steampowered.com/app/" + appId + "/")));
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 429) {
                throttle.cooldown(ProviderThrottle.retryAfter(e.getResponseHeaders() == null ? null
                        : e.getResponseHeaders().getFirst("Retry-After")));
            }
            log.warn("Steam respondió {} para app {}", e.getStatusCode().value(), appId);
            return ProviderResult.failed("Steam no está respondiendo (HTTP " + e.getStatusCode().value() + ")");
        } catch (RestClientException e) {
            log.warn("Error consultando Steam: {}", e.getMessage());
            return ProviderResult.failed("No se ha podido contactar con Steam");
        }
    }
}
