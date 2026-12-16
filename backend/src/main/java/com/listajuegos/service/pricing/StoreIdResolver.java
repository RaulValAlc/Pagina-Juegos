package com.listajuegos.service.pricing;

import com.fasterxml.jackson.databind.JsonNode;
import com.listajuegos.config.AppProperties;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.service.external.rawg.RawgClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

/**
 * Obtiene el App ID de Steam de un juego del catálogo: primero a partir de los enlaces de
 * tiendas de RAWG y, si no hay, mediante la búsqueda pública de la tienda de Steam
 * aceptando solo coincidencias exactas de nombre (para no asociar un juego equivocado).
 */
@Component
public class StoreIdResolver {

    private static final Logger log = LoggerFactory.getLogger(StoreIdResolver.class);

    private final RawgClient rawgClient;
    private final RestClient steamClient;
    private final AppProperties.Prices config;

    public StoreIdResolver(RawgClient rawgClient, RestClient.Builder externalRestClientBuilder, AppProperties props) {
        this.rawgClient = rawgClient;
        this.config = props.prices();
        this.steamClient = externalRestClientBuilder.clone().baseUrl("https://store.steampowered.com").build();
    }

    public Optional<Integer> resolveSteamAppId(CatalogGame game) {
        if (game.getRawgId() != null && rawgClient.isConfigured()) {
            try {
                Optional<Integer> fromRawg = rawgClient.steamAppId(game.getRawgId());
                if (fromRawg.isPresent()) {
                    return fromRawg;
                }
            } catch (Exception e) {
                log.debug("No se pudieron leer las tiendas de RAWG: {}", e.getMessage());
            }
        }
        return searchSteam(game.getName());
    }

    private Optional<Integer> searchSteam(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        try {
            JsonNode root = steamClient.get()
                    .uri(b -> b.path("/api/storesearch/")
                            .queryParam("term", name)
                            .queryParam("cc", config.country().toLowerCase(Locale.ROOT))
                            .queryParam("l", "spanish")
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            if (root == null) {
                return Optional.empty();
            }
            String wanted = normalize(name);
            for (JsonNode item : root.path("items")) {
                if ("app".equals(item.path("type").asText()) && wanted.equals(normalize(item.path("name").asText()))) {
                    return Optional.of(item.path("id").asInt());
                }
            }
        } catch (Exception e) {
            log.debug("Búsqueda en Steam fallida: {}", e.getMessage());
        }
        return Optional.empty();
    }

    static String normalize(String value) {
        String n = Normalizer.normalize(value.replaceAll("[™®©]", ""), Normalizer.Form.NFKD).replaceAll("\\p{M}", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }
}
