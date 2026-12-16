package com.listajuegos.service.pricing;

import com.listajuegos.config.AppProperties;
import com.listajuegos.dto.OfferResponse;
import com.listajuegos.dto.PriceSummary;
import com.listajuegos.dto.Times;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.entity.PriceOffer;
import com.listajuegos.enums.DealStatus;
import com.listajuegos.enums.PriceSource;
import com.listajuegos.enums.StoreType;
import com.listajuegos.repository.PriceOfferRepository;
import com.listajuegos.repository.PricePointRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lectura de precios ya almacenados (sin llamar a APIs externas). Calcula los resúmenes de
 * varios juegos con dos consultas en total, evitando el problema N+1 en la wishlist.
 */
@Service
@Transactional(readOnly = true)
public class PriceReadService {

    private static final Comparator<PriceOffer> BY_PRICE = Comparator.comparing(PriceOffer::getPrice)
            .thenComparing(o -> o.getStoreType() == StoreType.OFFICIAL ? 0 : 1);

    private final PriceOfferRepository offerRepository;
    private final PricePointRepository pointRepository;
    private final String currency;

    public PriceReadService(PriceOfferRepository offerRepository, PricePointRepository pointRepository,
                            AppProperties props) {
        this.offerRepository = offerRepository;
        this.pointRepository = pointRepository;
        this.currency = props.prices().currency();
    }

    public String currency() {
        return currency;
    }

    /** Ofertas comparables (misma moneda) ordenadas de menor a mayor precio. */
    public List<PriceOffer> comparableOffers(Long gameId) {
        return offerRepository.findForGame(gameId).stream()
                .filter(o -> currency.equalsIgnoreCase(o.getCurrency()))
                .sorted(BY_PRICE)
                .toList();
    }

    public Map<Long, RecordedStats> recordedStats(Collection<Long> gameIds) {
        if (gameIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, Object> minAt = new HashMap<>();
        pointRepository.firstTimeAtLow(gameIds, currency, PriceSource.APP)
                .forEach(r -> minAt.put(((Number) r[0]).longValue(), r[1]));
        Map<Long, Object> prevMin = new HashMap<>();
        pointRepository.lowBeforeCurrentLow(gameIds, currency, PriceSource.APP)
                .forEach(r -> prevMin.put(((Number) r[0]).longValue(), r[1]));
        Map<Long, RecordedStats> result = new HashMap<>();
        for (Object[] row : pointRepository.aggregates(gameIds, currency, PriceSource.APP)) {
            long id = ((Number) row[0]).longValue();
            result.put(id, RecordedStats.combine(row, minAt.get(id), prevMin.get(id)));
        }
        return result;
    }

    public PriceSummary summarize(CatalogGame game) {
        return summarize(List.of(game)).get(game.getId());
    }

    public Map<Long, PriceSummary> summarize(Collection<CatalogGame> games) {
        if (games.isEmpty()) {
            return Map.of();
        }
        Set<Long> ids = games.stream().map(CatalogGame::getId).collect(Collectors.toSet());
        Map<Long, List<PriceOffer>> offersByGame = offerRepository.findForGames(ids).stream()
                .filter(o -> currency.equalsIgnoreCase(o.getCurrency()))
                .collect(Collectors.groupingBy(o -> o.getCatalogGame().getId()));
        Map<Long, RecordedStats> stats = recordedStats(ids);

        Map<Long, PriceSummary> result = new HashMap<>();
        for (CatalogGame game : games) {
            List<PriceOffer> offers = new ArrayList<>(offersByGame.getOrDefault(game.getId(), List.of()));
            offers.sort(BY_PRICE);
            result.put(game.getId(), buildSummary(game, offers, stats.get(game.getId())));
        }
        return result;
    }

    PriceSummary buildSummary(CatalogGame game, List<PriceOffer> sortedOffers, RecordedStats stats) {
        PriceOffer best = sortedOffers.isEmpty() ? null : sortedOffers.get(0);
        PriceOffer bestOfficial = sortedOffers.stream()
                .filter(o -> o.getStoreType() == StoreType.OFFICIAL).findFirst().orElse(null);
        BigDecimal current = best == null ? null : best.getPrice();
        BigDecimal recordedLow = stats == null ? null : stats.min();
        DealStatus status = DealEvaluator.evaluate(current, stats, Times.nowUtc());
        boolean globalComparable = game.getGlobalLowPrice() != null
                && currency.equalsIgnoreCase(game.getGlobalLowCurrency());

        return new PriceSummary(
                currency,
                toResponse(best),
                toResponse(bestOfficial),
                recordedLow,
                stats == null ? null : Times.utc(stats.minAt()),
                stats == null ? null : stats.max(),
                stats == null ? null : stats.avg(),
                stats == null ? null : Times.utc(stats.firstAt()),
                current != null && recordedLow != null ? current.subtract(recordedLow) : null,
                DealEvaluator.diffPercent(current, recordedLow),
                globalComparable ? game.getGlobalLowPrice() : null,
                globalComparable ? game.getGlobalLowSource() : null,
                status,
                Times.utc(game.getPricesUpdatedAt()));
    }

    public static OfferResponse toResponse(PriceOffer o) {
        if (o == null) {
            return null;
        }
        return new OfferResponse(o.getStoreKey(), o.getStoreName(), o.getStoreType(), o.getProvider(),
                o.getPrice(), o.getRegularPrice(), o.getDiscountPercent(), o.getCurrency(), o.getActivation(),
                o.getEdition(), o.getRegion(), o.getFeesNote(), o.getStoreLowPrice(), o.getVoucher(), o.getUrl(),
                Times.utc(o.getFetchedAt()));
    }
}
