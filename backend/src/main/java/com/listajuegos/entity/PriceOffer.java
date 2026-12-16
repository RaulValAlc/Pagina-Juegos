package com.listajuegos.entity;

import com.listajuegos.enums.StoreType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Última oferta conocida de una tienda para un juego del catálogo. */
@Entity
@Table(name = "price_offers")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class PriceOffer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "catalog_game_id", nullable = false)
    private CatalogGame catalogGame;

    @Column(nullable = false, length = 30)
    private String provider;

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

    @Column(length = 120)
    private String activation;

    @Column(length = 120)
    private String edition;

    @Column(length = 20)
    private String region;

    @Column(name = "fees_note")
    private String feesNote;

    @Column(name = "store_low_price", precision = 10, scale = 2)
    private BigDecimal storeLowPrice;

    @Column(length = 100)
    private String voucher;

    @Column(length = 2000)
    private String url;

    @Column(name = "fetched_at", nullable = false)
    private LocalDateTime fetchedAt;
}
