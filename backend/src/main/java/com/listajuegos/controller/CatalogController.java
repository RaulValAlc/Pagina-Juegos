package com.listajuegos.controller;

import com.listajuegos.dto.*;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.security.AuthenticatedUser;
import com.listajuegos.security.RequestRateLimiter;
import com.listajuegos.service.CatalogService;
import com.listajuegos.service.GameService;
import com.listajuegos.service.Mappers;
import com.listajuegos.service.WishlistService;
import com.listajuegos.service.pricing.PriceHistoryService;
import com.listajuegos.service.pricing.PriceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Tag(name = "Catálogo y precios")
public class CatalogController {

    private final CatalogService catalogService;
    private final GameService gameService;
    private final WishlistService wishlistService;
    private final PriceService priceService;
    private final PriceHistoryService priceHistoryService;
    private final RequestRateLimiter rateLimiter;

    @GetMapping("/catalog/search")
    @Operation(summary = "Buscar juegos en RAWG (con caché)")
    public ResponseEntity<List<CatalogSearchResult>> search(@RequestParam("q") String query,
                                                            @AuthenticationPrincipal AuthenticatedUser user) {
        rateLimiter.checkPerMinute("search:" + user.id(), 60);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePrivate())
                .body(catalogService.search(query, user.id()));
    }

    @GetMapping("/catalog/status")
    @Operation(summary = "Disponibilidad del buscador y de los proveedores de precios")
    public Map<String, Object> status() {
        return Map.of("searchAvailable", catalogService.searchAvailable(),
                "priceProviders", priceService.providerConfiguration());
    }

    @GetMapping("/catalog/{id}")
    @Operation(summary = "Detalle de un juego con los datos personales del usuario")
    public GameDetailResponse detail(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        CatalogGame game = catalogService.ensureDetails(catalogService.get(id));
        return new GameDetailResponse(Mappers.toCatalog(game),
                gameService.findByCatalogGame(id, user.id()).orElse(null),
                wishlistService.findByCatalogGame(id, user.id()).orElse(null));
    }

    @GetMapping("/catalog/{id}/prices")
    @Operation(summary = "Comparador de precios (se refresca automáticamente si los datos están caducados)")
    public PriceComparisonResponse prices(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        rateLimiter.checkPerMinute("prices:" + user.id(), 30);
        return priceService.getComparison(id, false);
    }

    @PostMapping("/catalog/{id}/prices/refresh")
    @Operation(summary = "Forzar la actualización de precios (limitado)")
    public PriceComparisonResponse refreshPrices(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        rateLimiter.checkPerHour("refresh:" + user.id(), 30);
        return priceService.getComparison(id, true);
    }

    @GetMapping("/catalog/{id}/price-history")
    @Operation(summary = "Historial de precios por tienda. range: 7d, 30d, 90d, 1y, all")
    public PriceHistoryResponse priceHistory(@PathVariable Long id,
                                             @RequestParam(defaultValue = "90d") String range) {
        return priceHistoryService.getHistory(id, range);
    }
}
