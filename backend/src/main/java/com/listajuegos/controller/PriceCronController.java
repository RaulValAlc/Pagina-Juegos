package com.listajuegos.controller;

import com.listajuegos.service.pricing.PriceRefreshScheduler;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskExecutor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Permite lanzar desde fuera la actualización de precios (la usa el workflow de GitHub Actions).
 * En el plan gratuito de Render el backend se duerme y el @Scheduled interno casi nunca llega a
 * ejecutarse, así que GitHub lo despierta cada 6 horas con esta llamada.
 * Sin PRICES_CRON_TOKEN configurado el endpoint no existe (404).
 */
@Slf4j
@Hidden
@RestController
public class PriceCronController {

    private final byte[] token;
    private final ObjectProvider<PriceRefreshScheduler> scheduler;
    private final TaskExecutor executor;

    public PriceCronController(@Value("${app.prices.cron-token:}") String token,
                               ObjectProvider<PriceRefreshScheduler> scheduler,
                               @Qualifier("pricingExecutor") TaskExecutor executor) {
        this.token = token == null || token.isBlank() ? null : token.strip().getBytes(StandardCharsets.UTF_8);
        this.scheduler = scheduler;
        this.executor = executor;
    }

    @PostMapping("/api/internal/refresh-prices")
    public ResponseEntity<Void> refresh(@RequestHeader(value = "X-Cron-Token", required = false) String given) {
        if (token == null) {
            return ResponseEntity.notFound().build();
        }
        if (given == null || !MessageDigest.isEqual(token, given.getBytes(StandardCharsets.UTF_8))) {
            return ResponseEntity.status(403).build();
        }
        PriceRefreshScheduler job = scheduler.getIfAvailable();
        if (job == null) {
            return ResponseEntity.status(409).build();
        }
        log.info("Actualización de precios solicitada desde fuera");
        executor.execute(job::refreshWishlistedGames);
        return ResponseEntity.accepted().build();
    }
}
