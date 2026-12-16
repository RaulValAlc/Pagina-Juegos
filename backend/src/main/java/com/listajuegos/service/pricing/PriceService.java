package com.listajuegos.service.pricing;

import com.listajuegos.config.AppProperties;
import com.listajuegos.dto.PriceComparisonResponse;
import com.listajuegos.dto.ProviderStatus;
import com.listajuegos.dto.Times;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.entity.PriceOffer;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.CatalogGameRepository;
import com.listajuegos.service.pricing.provider.PriceProvider;
import com.listajuegos.service.pricing.provider.ProviderResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;

/**
 * Orquesta el comparador: decide cuándo refrescar (caché por antigüedad), consulta los
 * proveedores en paralelo con timeout global, aísla sus errores y delega la persistencia.
 */
@Service
public class PriceService {

    private static final Logger log = LoggerFactory.getLogger(PriceService.class);
    private static final Duration REFRESH_TIMEOUT = Duration.ofSeconds(25);
    private static final Duration STORE_ID_RETRY = Duration.ofDays(7);

    private final List<PriceProvider> providers;
    private final CatalogGameRepository catalogRepository;
    private final StoreIdResolver storeIdResolver;
    private final PricePersistenceService persistenceService;
    private final PriceReadService readService;
    private final ThreadPoolTaskExecutor executor;
    private final ThreadPoolTaskExecutor providerExecutor;
    private final AppProperties.Prices config;

    private final Set<Long> inProgress = ConcurrentHashMap.newKeySet();
    private final Map<Long, List<ProviderStatus>> lastStatuses = new ConcurrentHashMap<>();

    public PriceService(List<PriceProvider> providers, CatalogGameRepository catalogRepository,
                        StoreIdResolver storeIdResolver, PricePersistenceService persistenceService,
                        PriceReadService readService, @Qualifier("pricingExecutor") ThreadPoolTaskExecutor executor,
                        @Qualifier("providerExecutor") ThreadPoolTaskExecutor providerExecutor,
                        AppProperties props) {
        this.providerExecutor = providerExecutor;
        this.providers = providers;
        this.catalogRepository = catalogRepository;
        this.storeIdResolver = storeIdResolver;
        this.persistenceService = persistenceService;
        this.readService = readService;
        this.executor = executor;
        this.config = props.prices();
    }

    public PriceComparisonResponse getComparison(Long gameId, boolean forceRefresh) {
        CatalogGame game = findGame(gameId);
        LocalDateTime now = Times.nowUtc();
        String message = null;
        boolean stale = isStale(game, now);

        if (forceRefresh && game.getPricesUpdatedAt() != null
                && game.getPricesUpdatedAt().isAfter(now.minusMinutes(config.manualRefreshCooldownMinutes()))) {
            message = "Los precios se actualizaron hace menos de " + config.manualRefreshCooldownMinutes()
                    + " minutos; se muestran los datos guardados.";
        } else if (forceRefresh || stale) {
            if (!refresh(gameId)) {
                message = "Ya se están actualizando los precios de este juego; vuelve a consultarlo en unos segundos.";
            }
            game = findGame(gameId);
            stale = isStale(game, Times.nowUtc());
        }

        List<PriceOffer> offers = readService.comparableOffers(gameId);
        return new PriceComparisonResponse(
                gameId,
                config.country(),
                config.currency(),
                offers.stream().map(PriceReadService::toResponse).toList(),
                readService.summarize(game),
                statusesFor(gameId),
                Times.utc(game.getPricesUpdatedAt()),
                stale,
                message);
    }

    /** Refresca en segundo plano (por ejemplo, al añadir un juego a la wishlist). */
    public void refreshAsync(Long gameId) {
        executor.execute(() -> {
            try {
                refresh(gameId);
            } catch (Exception e) {
                log.warn("Refresco asíncrono fallido para el juego {}: {}", gameId, e.getMessage());
            }
        });
    }

    /**
     * Consulta todos los proveedores habilitados y guarda el resultado.
     *
     * @return false si ya había un refresco en curso para el mismo juego
     */
    public boolean refresh(Long gameId) {
        if (!inProgress.add(gameId)) {
            return false;
        }
        try {
            CatalogGame game = findGame(gameId);
            boolean attemptIds = game.getSteamAppId() == null && (game.getStoreIdsResolvedAt() == null
                    || game.getStoreIdsResolvedAt().isBefore(Times.nowUtc().minus(STORE_ID_RETRY)));
            Integer resolvedAppId = null;
            if (attemptIds) {
                resolvedAppId = storeIdResolver.resolveSteamAppId(game).orElse(null);
                game.setSteamAppId(resolvedAppId);
            }

            List<PriceProvider> enabled = providers.stream().filter(PriceProvider::isEnabled).toList();
            Map<PriceProvider, Future<ProviderResult>> futures = new LinkedHashMap<>();
            for (PriceProvider provider : enabled) {
                final CatalogGame snapshot = game;
                futures.put(provider, providerExecutor.submit(() -> provider.fetch(snapshot)));
            }

            long deadline = System.nanoTime() + REFRESH_TIMEOUT.toNanos();
            List<ProviderOutcome> outcomes = new ArrayList<>();
            for (var entry : futures.entrySet()) {
                outcomes.add(new ProviderOutcome(entry.getKey(), await(entry.getKey(), entry.getValue(), deadline)));
            }
            persistenceService.apply(gameId, resolvedAppId, attemptIds, outcomes);
            lastStatuses.put(gameId, buildStatuses(outcomes));
            return true;
        } finally {
            inProgress.remove(gameId);
        }
    }

    public List<ProviderStatus> providerConfiguration() {
        return providers.stream()
                .map(p -> new ProviderStatus(p.key(), p.displayName(), p.isEnabled(), p.isEnabled(),
                        p.isEnabled() ? null : p.disabledReason()))
                .toList();
    }

    private ProviderResult await(PriceProvider provider, Future<ProviderResult> future, long deadlineNanos) {
        try {
            long remaining = Math.max(0, deadlineNanos - System.nanoTime());
            ProviderResult result = future.get(remaining, TimeUnit.NANOSECONDS);
            return result == null ? ProviderResult.failed("Respuesta vacía") : result;
        } catch (TimeoutException e) {
            future.cancel(true);
            log.warn("Timeout consultando {}", provider.key());
            return ProviderResult.failed("Tiempo de espera agotado");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ProviderResult.failed("Consulta interrumpida");
        } catch (ExecutionException | CancellationException e) {
            log.warn("Error inesperado en el proveedor {}", provider.key(), e);
            return ProviderResult.failed("Error inesperado del proveedor");
        }
    }

    private List<ProviderStatus> buildStatuses(List<ProviderOutcome> outcomes) {
        Map<String, ProviderStatus> byKey = new LinkedHashMap<>();
        for (PriceProvider p : providers) {
            byKey.put(p.key(), new ProviderStatus(p.key(), p.displayName(), p.isEnabled(), p.isEnabled(),
                    p.isEnabled() ? null : p.disabledReason()));
        }
        for (ProviderOutcome o : outcomes) {
            byKey.put(o.provider().key(), new ProviderStatus(o.provider().key(), o.provider().displayName(), true,
                    o.result().success(), o.result().message()));
        }
        return List.copyOf(byKey.values());
    }

    private List<ProviderStatus> statusesFor(Long gameId) {
        return lastStatuses.getOrDefault(gameId, providerConfiguration());
    }

    private boolean isStale(CatalogGame game, LocalDateTime now) {
        return game.getPricesUpdatedAt() == null
                || game.getPricesUpdatedAt().isBefore(now.minusMinutes(config.staleAfterMinutes()));
    }

    private CatalogGame findGame(Long gameId) {
        return catalogRepository.findById(gameId)
                .orElseThrow(() -> new ResourceNotFoundException("Juego no encontrado"));
    }
}
