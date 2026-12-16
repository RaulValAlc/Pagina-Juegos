package com.listajuegos.service.pricing;

import com.listajuegos.config.AppProperties;
import com.listajuegos.dto.Times;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.entity.PriceOffer;
import com.listajuegos.entity.PricePoint;
import com.listajuegos.enums.PriceSource;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.CatalogGameRepository;
import com.listajuegos.repository.PriceOfferRepository;
import com.listajuegos.repository.PricePointRepository;
import com.listajuegos.service.NotificationService;
import com.listajuegos.service.pricing.provider.FetchedOffer;
import com.listajuegos.service.pricing.provider.HistoricalPrice;
import com.listajuegos.service.pricing.provider.ItadPriceProvider;
import com.listajuegos.service.pricing.provider.ProviderResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;


/**
 * Guarda en una única transacción el resultado de consultar los proveedores: ofertas actuales,
 * puntos del historial, mínimo global, identificadores externos y alertas de la wishlist.
 */
@Service
public class PricePersistenceService {

    /** Aunque el precio no cambie, se registra un punto diario para que la gráfica sea continua. */
    private static final Duration HEARTBEAT = Duration.ofHours(20);

    private final CatalogGameRepository catalogRepository;
    private final PriceOfferRepository offerRepository;
    private final PricePointRepository pointRepository;
    private final PriceReadService readService;
    private final NotificationService notificationService;
    private final String currency;

    public PricePersistenceService(CatalogGameRepository catalogRepository, PriceOfferRepository offerRepository,
                                   PricePointRepository pointRepository, PriceReadService readService,
                                   NotificationService notificationService, AppProperties props) {
        this.catalogRepository = catalogRepository;
        this.offerRepository = offerRepository;
        this.pointRepository = pointRepository;
        this.readService = readService;
        this.notificationService = notificationService;
        this.currency = props.prices().currency();
    }

    @Transactional
    public void apply(Long gameId, Integer resolvedSteamAppId, boolean storeIdsAttempted, List<ProviderOutcome> outcomes) {
        CatalogGame game = catalogRepository.findById(gameId)
                .orElseThrow(() -> new ResourceNotFoundException("Juego no encontrado"));
        LocalDateTime now = Times.nowUtc();

        if (storeIdsAttempted) {
            if (game.getSteamAppId() == null && resolvedSteamAppId != null) {
                game.setSteamAppId(resolvedSteamAppId);
            }
            game.setStoreIdsResolvedAt(now);
        }

        RecordedStats before = readService.recordedStats(List.of(gameId)).get(gameId);
        BigDecimal previousRecordedLow = before == null ? null : before.min();

        for (ProviderOutcome outcome : outcomes) {
            ProviderResult result = outcome.result();
            if (!result.success()) {
                continue; // Se conservan las últimas ofertas conocidas de ese proveedor.
            }
            String provider = outcome.provider().key();
            offerRepository.deleteForProvider(gameId, provider);
            for (FetchedOffer fetched : result.offers()) {
                offerRepository.save(toEntity(game, provider, fetched, now));
                recordAppPoint(game, fetched, now);
            }
            if (result.itadId() != null) {
                game.setItadId(result.itadId());
            }
            ProviderResult.GlobalLow low = result.globalLow();
            if (low != null && low.price() != null && currency.equalsIgnoreCase(low.currency())) {
                game.setGlobalLowPrice(low.price());
                game.setGlobalLowCurrency(low.currency());
                game.setGlobalLowSource(low.source());
            }
            if (!result.history().isEmpty()) {
                importHistory(game, result.history());
            }
            if (ItadPriceProvider.KEY.equals(provider) && result.itadId() != null && game.getHistoryImportedAt() == null) {
                game.setHistoryImportedAt(now);
            }
        }
        game.setPricesUpdatedAt(now);
        offerRepository.flush();

        List<PriceOffer> current = readService.comparableOffers(gameId);
        if (!current.isEmpty()) {
            PriceOffer best = current.get(0);
            notificationService.onPricesUpdated(game, best.getPrice(), best.getStoreName(), previousRecordedLow);
        }
    }

    private void recordAppPoint(CatalogGame game, FetchedOffer offer, LocalDateTime now) {
        var last = pointRepository.findFirstByCatalogGameIdAndStoreKeyAndSourceOrderByRecordedAtDesc(
                game.getId(), offer.storeKey(), PriceSource.APP);
        boolean changed = last.isEmpty()
                || last.get().getPrice().compareTo(offer.price()) != 0
                || !last.get().getCurrency().equalsIgnoreCase(offer.currency())
                || last.get().getRecordedAt().isBefore(now.minus(HEARTBEAT));
        if (changed) {
            pointRepository.save(PricePoint.builder()
                    .catalogGame(game)
                    .storeKey(offer.storeKey())
                    .storeName(offer.storeName())
                    .storeType(offer.storeType())
                    .price(offer.price())
                    .regularPrice(offer.regularPrice())
                    .discountPercent(offer.discountPercent())
                    .currency(offer.currency())
                    .source(PriceSource.APP)
                    .recordedAt(now)
                    .build());
        }
    }

    private void importHistory(CatalogGame game, List<HistoricalPrice> history) {
        for (HistoricalPrice h : history) {
            if (pointRepository.existsByCatalogGameIdAndStoreKeyAndSourceAndRecordedAt(
                    game.getId(), h.storeKey(), PriceSource.ITAD, h.recordedAt())) {
                continue;
            }
            pointRepository.save(PricePoint.builder()
                    .catalogGame(game)
                    .storeKey(h.storeKey())
                    .storeName(h.storeName())
                    .storeType(h.storeType())
                    .price(h.price())
                    .regularPrice(h.regularPrice())
                    .discountPercent(h.discountPercent())
                    .currency(h.currency())
                    .source(PriceSource.ITAD)
                    .recordedAt(h.recordedAt())
                    .build());
        }
    }

    private static PriceOffer toEntity(CatalogGame game, String provider, FetchedOffer f, LocalDateTime now) {
        return PriceOffer.builder()
                .catalogGame(game)
                .provider(provider)
                .storeKey(f.storeKey())
                .storeName(truncate(f.storeName(), 120))
                .storeType(f.storeType())
                .price(f.price())
                .regularPrice(f.regularPrice())
                .discountPercent(f.discountPercent())
                .currency(f.currency())
                .activation(truncate(f.activation(), 120))
                .edition(truncate(f.edition(), 120))
                .region(truncate(f.region(), 20))
                .feesNote(truncate(f.feesNote(), 255))
                .storeLowPrice(f.storeLowPrice())
                .voucher(truncate(f.voucher(), 100))
                .url(truncate(f.url(), 2000))
                .fetchedAt(now)
                .build();
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

}
