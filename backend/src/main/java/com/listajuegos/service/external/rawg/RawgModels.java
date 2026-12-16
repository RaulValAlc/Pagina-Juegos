package com.listajuegos.service.external.rawg;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.util.List;

/** Subconjunto de la respuesta JSON de la API de RAWG que usa la aplicación. */
public final class RawgModels {
    private RawgModels() {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Page<T>(Integer count, List<T> results) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Game(
            Integer id,
            String slug,
            String name,
            String released,
            @JsonProperty("background_image") String backgroundImage,
            BigDecimal rating,
            Integer metacritic,
            List<PlatformEntry> platforms,
            List<Named> genres
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GameDetails(
            Integer id,
            String slug,
            String name,
            @JsonProperty("description_raw") String descriptionRaw,
            String released,
            @JsonProperty("background_image") String backgroundImage,
            BigDecimal rating,
            Integer metacritic,
            String website,
            List<PlatformEntry> platforms,
            List<Named> genres,
            List<Named> developers,
            List<Named> publishers
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PlatformEntry(Named platform) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Named(Integer id, String name, String slug) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record StoreLink(Integer id, @JsonProperty("store_id") Integer storeId, String url) {
    }
}
