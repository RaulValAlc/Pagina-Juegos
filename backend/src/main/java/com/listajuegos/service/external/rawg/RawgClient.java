package com.listajuegos.service.external.rawg;

import com.listajuegos.config.AppProperties;
import com.listajuegos.config.CacheConfig;
import com.listajuegos.exception.ExternalServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cliente de la API de RAWG (https://rawg.io/apidocs). La clave se envía como parámetro
 * {@code key}. Las respuestas se cachean para respetar la cuota mensual del plan gratuito.
 */
@Component
public class RawgClient {

    private static final Logger log = LoggerFactory.getLogger(RawgClient.class);
    private static final Pattern STEAM_APP_URL = Pattern.compile("store\\.steampowered\\.com/app/(\\d{1,9})");

    private final AppProperties.Rawg config;
    private final RestClient restClient;

    public RawgClient(AppProperties props, RestClient.Builder externalRestClientBuilder) {
        this.config = props.rawg();
        this.restClient = externalRestClientBuilder.clone().baseUrl(config.baseUrl()).build();
    }

    public boolean isConfigured() {
        return config.configured();
    }

    @Cacheable(cacheNames = CacheConfig.RAWG_SEARCH, key = "#normalizedQuery")
    public List<RawgModels.Game> search(String normalizedQuery) {
        ensureConfigured();
        RawgModels.Page<RawgModels.Game> page = call(() -> restClient.get()
                .uri(b -> b.path("/games")
                        .queryParam("key", config.key())
                        .queryParam("search", normalizedQuery)
                        .queryParam("search_precise", true)
                        .queryParam("page_size", 10)
                        .build())
                .retrieve()
                .body(new ParameterizedTypeReference<RawgModels.Page<RawgModels.Game>>() { }));
        return page == null || page.results() == null ? List.of() : page.results();
    }

    @Cacheable(cacheNames = CacheConfig.RAWG_DETAILS, key = "#rawgId")
    public RawgModels.GameDetails details(int rawgId) {
        ensureConfigured();
        return call(() -> restClient.get()
                .uri(b -> b.path("/games/{id}").queryParam("key", config.key()).build(rawgId))
                .retrieve()
                .body(RawgModels.GameDetails.class));
    }

    /** Busca el enlace de Steam entre las tiendas del juego en RAWG y extrae el App ID. */
    @Cacheable(cacheNames = CacheConfig.RAWG_STORES, key = "#rawgId")
    public Optional<Integer> steamAppId(int rawgId) {
        ensureConfigured();
        RawgModels.Page<RawgModels.StoreLink> page = call(() -> restClient.get()
                .uri(b -> b.path("/games/{id}/stores").queryParam("key", config.key()).build(rawgId))
                .retrieve()
                .body(new ParameterizedTypeReference<RawgModels.Page<RawgModels.StoreLink>>() { }));
        if (page == null || page.results() == null) {
            return Optional.empty();
        }
        return page.results().stream()
                .map(RawgModels.StoreLink::url)
                .map(RawgClient::extractSteamAppId)
                .flatMap(Optional::stream)
                .findFirst();
    }

    public static Optional<Integer> extractSteamAppId(String url) {
        if (url == null) {
            return Optional.empty();
        }
        Matcher m = STEAM_APP_URL.matcher(url);
        return m.find() ? Optional.of(Integer.parseInt(m.group(1))) : Optional.empty();
    }

    private void ensureConfigured() {
        if (!isConfigured()) {
            throw new ExternalServiceException(
                    "El buscador de juegos no está disponible: falta configurar RAWG_API_KEY en el servidor.");
        }
    }

    private <T> T call(java.util.function.Supplier<T> request) {
        try {
            return request.get();
        } catch (RestClientResponseException e) {
            HttpStatusCode status = e.getStatusCode();
            log.warn("RAWG respondió {}", status.value());
            if (status.value() == 401 || status.value() == 403) {
                throw new ExternalServiceException("La clave de RAWG no es válida o ha excedido su cuota.", e);
            }
            if (status.value() == 404) {
                throw new com.listajuegos.exception.ResourceNotFoundException("Juego no encontrado en RAWG");
            }
            throw new ExternalServiceException("RAWG no está respondiendo correctamente. Inténtalo más tarde.", e);
        } catch (RestClientException e) {
            log.warn("Error contactando con RAWG: {}", e.getMessage());
            throw new ExternalServiceException("No se ha podido contactar con RAWG. Inténtalo más tarde.", e);
        }
    }
}
