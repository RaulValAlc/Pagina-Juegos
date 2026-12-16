package com.listajuegos.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Catálogo global de videojuegos, compartido por todos los usuarios.
 * Los datos personales (estado, puntuación, reseña...) viven en {@link LibraryEntry}.
 */
@Entity
@Table(name = "catalog_games")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CatalogGame {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rawg_id", unique = true)
    private Integer rawgId;

    private String slug;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "cover_url", length = 1000)
    private String coverUrl;

    @Column(name = "release_date")
    private LocalDate releaseDate;

    @Column(precision = 4, scale = 2)
    private BigDecimal rating;

    private Integer metacritic;

    @Column(length = 500)
    private String genres;

    @Column(length = 500)
    private String developers;

    @Column(length = 500)
    private String publishers;

    @Column(length = 1000)
    private String platforms;

    @Column(length = 1000)
    private String website;

    @Column(name = "steam_app_id")
    private Integer steamAppId;

    @Column(name = "itad_id", length = 64)
    private String itadId;

    @Column(name = "details_fetched_at")
    private LocalDateTime detailsFetchedAt;

    @Column(name = "store_ids_resolved_at")
    private LocalDateTime storeIdsResolvedAt;

    @Column(name = "prices_updated_at")
    private LocalDateTime pricesUpdatedAt;

    @Column(name = "history_imported_at")
    private LocalDateTime historyImportedAt;

    @Column(name = "global_low_price", precision = 10, scale = 2)
    private BigDecimal globalLowPrice;

    @Column(name = "global_low_currency", length = 3)
    private String globalLowCurrency;

    @Column(name = "global_low_source", length = 100)
    private String globalLowSource;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
