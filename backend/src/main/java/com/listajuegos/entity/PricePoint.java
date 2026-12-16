package com.listajuegos.entity;

import com.listajuegos.enums.PriceSource;
import com.listajuegos.enums.StoreType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Punto del historial de precios de un juego en una tienda. */
@Entity
@Table(name = "price_history")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PricePoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "catalog_game_id", nullable = false)
    private CatalogGame catalogGame;

    @Column(name = "store_key", nullable = false, length = 60)
    private String storeKey;

    @Column(name = "store_name", nullable = false, length = 120)
    private String storeName;

    @Enumerated(EnumType.STRING)
    @Column(name = "store_type", nullable = false, length = 20)
    private StoreType storeType;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "regular_price", precision = 10, scale = 2)
    private BigDecimal regularPrice;

    @Column(name = "discount_percent")
    private Integer discountPercent;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PriceSource source;

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;
}
