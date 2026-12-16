package com.listajuegos.integration;

import com.listajuegos.entity.CatalogGame;
import com.listajuegos.enums.StoreType;
import com.listajuegos.service.pricing.provider.FetchedOffer;
import com.listajuegos.service.pricing.provider.PriceProvider;
import com.listajuegos.service.pricing.provider.ProviderResult;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.math.BigDecimal;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/** Proveedor de precios controlado por las pruebas (sustituye a las APIs reales). */
@TestConfiguration
public class FakePriceProviderConfig {

    public static final AtomicReference<BigDecimal> PRICE = new AtomicReference<>(new BigDecimal("20.00"));

    @Bean
    PriceProvider fakePriceProvider() {
        return new PriceProvider() {
            @Override
            public String key() {
                return "fake";
            }

            @Override
            public String displayName() {
                return "Tienda de pruebas";
            }

            @Override
            public boolean isEnabled() {
                return true;
            }

            @Override
            public String disabledReason() {
                return null;
            }

            @Override
            public ProviderResult fetch(CatalogGame game) {
                BigDecimal price = PRICE.get();
                return ProviderResult.ok(List.of(new FetchedOffer("fake:store", "Tienda de pruebas",
                        StoreType.OFFICIAL, price, new BigDecimal("40.00"), null, "EUR", "Steam", "Estándar",
                        "ES", null, null, null, "https://example.com/oferta")));
            }
        };
    }
}
