package com.listajuegos.service.pricing.provider;

import com.fasterxml.jackson.databind.JsonNode;
import com.listajuegos.config.AppProperties;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.enums.StoreType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;

/**
 * IsThereAnyDeal API v2 (especificación OpenAPI oficial: github.com/IsThereAnyDeal/API).
 * Agrega tiendas oficiales/autorizadas (Steam, GOG, Epic, Fanatical, Green Man Gaming,
 * Humble Store, GamersGate...). No incluye marketplaces de claves.
 * <ul>
 *   <li>GET  /games/lookup/v1?appid=|title=  -> id de juego ITAD</li>
 *   <li>POST /games/prices/v3?country=      -> ofertas actuales + historyLow</li>
 *   <li>GET  /games/history/v2?id=&since=   -> historial de cambios de precio</li>
 * </ul>
 * Límite documentado: 1000 peticiones / 5 min por aplicación; 429 con Retry-After.
 * Condiciones: no se alteran precios ni URLs (se conservan los enlaces de ITAD).
 */
@Component
public class ItadPriceProvider implements PriceProvider {

    private static final Logger log = LoggerFactory.getLogger(ItadPriceProvider.class);
    public static final String KEY = "itad";
    private static final int STEAM_SHOP_ID = 61;

    private final AppProperties.Prices config;
    private final RestClient restClient;
    private final ProviderThrottle throttle = new ProviderThrottle(Duration.ofMillis(350));

    public ItadPriceProvider(AppProperties props, RestClient.Builder externalRestClientBuilder) {
        this.config = props.prices();
        this.restClient = externalRestClientBuilder.clone()
                .baseUrl("https://api.isthereanydeal.com")
                .defaultHeader("ITAD-API-Key", config.itad().key() == null ? "" : config.itad().key())
                .build();
    }

    @Override
    public String key() {
        return KEY;
    }

    @Override
    public String displayName() {
        return "IsThereAnyDeal (tiendas oficiales)";
    }

    @Override
    public boolean isEnabled() {
        return config.itad().configured();
    }

    @Override
    public String disabledReason() {
        return "Falta ITAD_API_KEY (gratuita en isthereanydeal.com/apps/my/)";
    }

    @Override
    public ProviderResult fetch(CatalogGame game) {
        try {
            String itadId = game.getItadId() != null ? game.getItadId() : lookup(game);
            if (itadId == null) {
                return ProviderResult.skipped("IsThereAnyDeal no reconoce este juego");
            }
            List<FetchedOffer> offers = new ArrayList<>();
            ProviderResult.GlobalLow globalLow = null;

            JsonNode prices = post("/games/prices/v3", itadId);
            if (prices != null && prices.isArray() && !prices.isEmpty()) {
                JsonNode entry = prices.get(0);
                JsonNode low = entry.path("historyLow").path("all");
                if (!low.isMissingNode() && !low.isNull()) {
                    globalLow = new ProviderResult.GlobalLow(Money.fromDecimal(low.get("amount")),
                            low.path("currency").asText(null), "IsThereAnyDeal (tiendas oficiales)");
                }
                for (JsonNode deal : entry.path("deals")) {
                    FetchedOffer offer = toOffer(deal);
                    if (offer != null) {
                        offers.add(offer);
                    }
                }
            }

            List<HistoricalPrice> history = game.getHistoryImportedAt() == null ? history(itadId) : List.of();
            return new ProviderResult(true, offers, globalLow, history, itadId, null);
        } catch (RateLimitedException e) {
            return ProviderResult.failed("Límite de peticiones de IsThereAnyDeal alcanzado; se reintentará más tarde");
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 429) {
                throttle.cooldown(ProviderThrottle.retryAfter(e.getResponseHeaders() == null ? null
                        : e.getResponseHeaders().getFirst("Retry-After")));
                return ProviderResult.failed("Límite de peticiones de IsThereAnyDeal alcanzado");
            }
            log.warn("IsThereAnyDeal respondió {}", e.getStatusCode().value());
            String hint = e.getStatusCode().value() == 401 || e.getStatusCode().value() == 403
                    ? " (revisa ITAD_API_KEY)" : "";
            return ProviderResult.failed("IsThereAnyDeal devolvió un error HTTP " + e.getStatusCode().value() + hint);
        } catch (RestClientException e) {
            log.warn("Error consultando IsThereAnyDeal: {}", e.getMessage());
            return ProviderResult.failed("No se ha podido contactar con IsThereAnyDeal");
        }
    }

    private String lookup(CatalogGame game) {
        acquire();
        JsonNode node = restClient.get()
                .uri(b -> {
                    b.path("/games/lookup/v1");
                    if (game.getSteamAppId() != null) {
                        b.queryParam("appid", game.getSteamAppId());
                    } else {
                        b.queryParam("title", game.getName());
                    }
                    return b.build();
                })
                .retrieve()
                .body(JsonNode.class);
        if (node != null && node.path("found").asBoolean(false)) {
            return node.path("game").path("id").asText(null);
        }
        return null;
    }

    private JsonNode post(String path, String itadId) {
        acquire();
        return restClient.post()
                .uri(b -> b.path(path)
                        .queryParam("country", config.country())
                        .queryParam("capacity", 0)
                        .build())
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(itadId))
                .retrieve()
                .body(JsonNode.class);
    }

    private List<HistoricalPrice> history(String itadId) {
        acquire();
        String since = OffsetDateTime.now(ZoneOffset.UTC).minusYears(1).withNano(0).toString();
        JsonNode node = restClient.get()
                .uri(b -> b.path("/games/history/v2")
                        .queryParam("id", itadId)
                        .queryParam("country", config.country())
                        .queryParam("since", since)
                        .build())
                .retrieve()
                .body(JsonNode.class);
        List<HistoricalPrice> points = new ArrayList<>();
        if (node == null || !node.isArray()) {
            return points;
        }
        for (JsonNode item : node) {
            JsonNode shop = item.path("shop");
            JsonNode deal = item.path("deal");
            var price = Money.fromDecimal(deal.path("price").get("amount"));
            String currency = deal.path("price").path("currency").asText(null);
            String ts = item.path("timestamp").asText(null);
            if (price == null || currency == null || ts == null) {
                continue;
            }
            LocalDateTime at = OffsetDateTime.parse(ts).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
            int shopId = shop.path("id").asInt();
            points.add(new HistoricalPrice(storeKey(shopId), shop.path("name").asText("Tienda"),
                    StoreType.OFFICIAL, price, Money.fromDecimal(deal.path("regular").get("amount")),
                    deal.path("cut").isInt() ? deal.get("cut").asInt() : null, currency, at));
        }
        return points;
    }

    private FetchedOffer toOffer(JsonNode deal) {
        int shopId = deal.path("shop").path("id").asInt();
        // Steam se consulta directamente con SteamPriceProvider para no duplicarlo.
        if (shopId == STEAM_SHOP_ID && config.steam().enabled()) {
            return null;
        }
        var price = Money.fromDecimal(deal.path("price").get("amount"));
        String currency = deal.path("price").path("currency").asText(null);
        if (price == null || currency == null) {
            return null;
        }
        StringJoiner drm = new StringJoiner(", ");
        deal.path("drm").forEach(d -> drm.add(d.path("name").asText()));
        return new FetchedOffer(
                storeKey(shopId),
                deal.path("shop").path("name").asText("Tienda"),
                StoreType.OFFICIAL,
                price,
                Money.fromDecimal(deal.path("regular").get("amount")),
                deal.path("cut").isInt() ? deal.get("cut").asInt() : null,
                currency,
                drm.length() > 0 ? drm.toString() : null,
                null,
                config.country(),
                null,
                Money.fromDecimal(deal.path("storeLow").get("amount")),
                deal.path("voucher").isTextual() ? deal.get("voucher").asText() : null,
                deal.path("url").asText(null));
    }

    /** La tienda Steam comparte serie con SteamPriceProvider para que su historial sea continuo. */
    static String storeKey(int shopId) {
        return shopId == STEAM_SHOP_ID ? SteamPriceProvider.STORE_KEY : "itad:" + shopId;
    }

    private void acquire() {
        if (!throttle.acquire(Duration.ofSeconds(8))) {
            throw new RateLimitedException();
        }
    }

    private static class RateLimitedException extends RuntimeException {
    }
}
