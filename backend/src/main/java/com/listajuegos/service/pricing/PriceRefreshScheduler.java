package com.listajuegos.service.pricing;

import com.listajuegos.config.AppProperties;
import com.listajuegos.dto.Times;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.repository.CatalogGameRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Tarea periódica: actualiza los precios de los juegos que están en alguna wishlist,
 * empezando por los más antiguos y en lotes limitados para respetar los límites de las APIs
 * (cada proveedor aplica además su propio control de ritmo).
 */
@Component
@ConditionalOnProperty(prefix = "app.prices", name = "scheduler-enabled", havingValue = "true", matchIfMissing = true)
public class PriceRefreshScheduler {

    private static final Logger log = LoggerFactory.getLogger(PriceRefreshScheduler.class);

    private final CatalogGameRepository catalogRepository;
    private final PriceService priceService;
    private final AppProperties.Prices config;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public PriceRefreshScheduler(CatalogGameRepository catalogRepository, PriceService priceService,
                                 AppProperties props) {
        this.catalogRepository = catalogRepository;
        this.priceService = priceService;
        this.config = props.prices();
    }

    @Scheduled(cron = "${app.prices.refresh-cron:0 15 */6 * * *}", zone = "UTC")
    public void refreshWishlistedGames() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        try {
            // Margen de 30 min para no saltarse juegos que caducan justo entre dos ejecuciones.
            var staleBefore = Times.nowUtc().minusMinutes(Math.max(0, config.staleAfterMinutes() - 30));
            List<CatalogGame> games = catalogRepository.findWishlistedWithStalePrices(
                    staleBefore, PageRequest.of(0, config.refreshBatchSize()));
            if (games.isEmpty()) {
                return;
            }
            log.info("Actualizando precios de {} juegos en wishlists", games.size());
            int ok = 0;
            for (CatalogGame game : games) {
                try {
                    if (priceService.refresh(game.getId())) {
                        ok++;
                    }
                } catch (Exception e) {
                    log.warn("No se pudieron actualizar los precios del juego {}: {}", game.getId(), e.getMessage());
                }
            }
            log.info("Actualización de precios terminada: {}/{} juegos", ok, games.size());
        } finally {
            running.set(false);
        }
    }
}
