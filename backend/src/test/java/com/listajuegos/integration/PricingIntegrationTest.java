package com.listajuegos.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.listajuegos.repository.CatalogGameRepository;
import com.listajuegos.service.pricing.PriceService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PricingIntegrationTest extends IntegrationTestBase {

    @Autowired
    PriceService priceService;

    @Autowired
    CatalogGameRepository catalogRepository;

    @Test
    void wishlistPricesHistoryAlertsAndIsolation() throws Exception {
        when(storeIdResolver.resolveSteamAppId(any())).thenReturn(Optional.empty());
        FakePriceProviderConfig.PRICE.set(new BigDecimal("20.00"));
        TestUser alice = registerUser();
        TestUser bob = registerUser();

        JsonNode item = read(mvc.perform(auth(jsonBody(post("/api/wishlist"),
                        Map.of("name", "Juego Con Precio", "targetPrice", 15)), alice))
                .andExpect(status().isCreated()).andReturn());
        long itemId = item.get("id").asLong();
        long catalogId = item.get("catalogGameId").asLong();
        assertThat(item.get("platform").asText()).isEqualTo("PC");

        // El alta lanza una consulta de precios en segundo plano.
        waitForPrices(catalogId);

        mvc.perform(auth(get("/api/catalog/" + catalogId + "/prices"), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offers[0].storeName").value("Tienda de pruebas"))
                .andExpect(jsonPath("$.offers[0].price").value(20.00))
                .andExpect(jsonPath("$.currency").value("EUR"))
                .andExpect(jsonPath("$.summary.dealStatus").value("NO_HISTORY"));

        // Baja el precio por debajo del objetivo -> alerta de precio objetivo + nuevo mínimo.
        FakePriceProviderConfig.PRICE.set(new BigDecimal("12.00"));
        assertThat(priceService.refresh(catalogId)).isTrue();

        mvc.perform(auth(get("/api/notifications/unread-count"), alice))
                .andExpect(jsonPath("$.count").value(2));
        mvc.perform(auth(get("/api/notifications"), alice))
                .andExpect(jsonPath("$.content[?(@.type == 'TARGET_PRICE_REACHED')]").exists())
                .andExpect(jsonPath("$.content[?(@.type == 'NEW_LOW')]").exists());
        mvc.perform(auth(get("/api/notifications/unread-count"), bob))
                .andExpect(jsonPath("$.count").value(0));

        // Un segundo refresco con el mismo precio no repite la alerta de objetivo.
        priceService.refresh(catalogId);
        mvc.perform(auth(get("/api/notifications/unread-count"), alice))
                .andExpect(jsonPath("$.count").value(2));

        mvc.perform(auth(get("/api/catalog/" + catalogId + "/price-history").param("range", "30d"), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.stores[0].points.length()").value(2))
                .andExpect(jsonPath("$.stats.recordedLow").value(12.00))
                .andExpect(jsonPath("$.stats.recordedHigh").value(20.00))
                .andExpect(jsonPath("$.stats.currentLowest").value(12.00));
        mvc.perform(auth(get("/api/catalog/" + catalogId + "/price-history").param("range", "5y"), alice))
                .andExpect(status().isBadRequest());

        mvc.perform(auth(get("/api/wishlist").param("sort", "price"), alice))
                .andExpect(jsonPath("$[0].targetReached").value(true))
                .andExpect(jsonPath("$[0].pricing.bestOffer.price").value(12.00))
                .andExpect(jsonPath("$[0].pricing.recordedLow").value(12.00))
                .andExpect(jsonPath("$[0].pricing.dealStatus").value("NEW_LOW"));

        mvc.perform(auth(get("/api/dashboard"), alice))
                .andExpect(jsonPath("$.featuredDeals[0].catalogGameId").value(catalogId))
                .andExpect(jsonPath("$.unreadNotifications").value(2));

        // Plataforma de consola -> no se compara con tiendas de PC.
        mvc.perform(auth(jsonBody(patch("/api/wishlist/" + itemId), Map.of("platform", "PlayStation 5")), alice))
                .andExpect(jsonPath("$.priceComparable").value(false))
                .andExpect(jsonPath("$.pricing.dealStatus").value("UNSUPPORTED_PLATFORM"));

        // Aislamiento de la wishlist.
        mvc.perform(auth(get("/api/wishlist"), bob)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(auth(delete("/api/wishlist/" + itemId), bob)).andExpect(status().isNotFound());
        mvc.perform(auth(post("/api/wishlist/" + itemId + "/purchase"), bob)).andExpect(status().isNotFound());

        // Duplicado y compra (pasa a la biblioteca)
        mvc.perform(auth(jsonBody(post("/api/wishlist"), Map.of("catalogGameId", catalogId)), alice))
                .andExpect(status().isConflict());
        mvc.perform(auth(post("/api/wishlist/" + itemId + "/purchase"), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PURCHASED"));
        mvc.perform(auth(get("/api/wishlist"), alice)).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(auth(get("/api/catalog/" + catalogId), alice))
                .andExpect(jsonPath("$.libraryEntry.status").value("PURCHASED"))
                .andExpect(jsonPath("$.wishlistItem").doesNotExist());
    }

    private void waitForPrices(long catalogId) throws InterruptedException {
        for (int i = 0; i < 50; i++) {
            if (catalogRepository.findById(catalogId).orElseThrow().getPricesUpdatedAt() != null) {
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Los precios no se consultaron en segundo plano");
    }
}
