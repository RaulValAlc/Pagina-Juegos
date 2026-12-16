package com.listajuegos.service.pricing;

import com.listajuegos.config.AppProperties;
import com.listajuegos.dto.PriceHistoryResponse;
import com.listajuegos.dto.Times;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.entity.PriceOffer;
import com.listajuegos.entity.PricePoint;
import com.listajuegos.exception.BadRequestException;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.CatalogGameRepository;
import com.listajuegos.repository.PricePointRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class PriceHistoryService {

    private static final Map<String, Integer> RANGES = Map.of("7d", 7, "30d", 30, "90d", 90, "1y", 365);

    private final CatalogGameRepository catalogRepository;
    private final PricePointRepository pointRepository;
    private final PriceReadService readService;
    private final String currency;

    public PriceHistoryService(CatalogGameRepository catalogRepository, PricePointRepository pointRepository,
                               PriceReadService readService, AppProperties props) {
        this.catalogRepository = catalogRepository;
        this.pointRepository = pointRepository;
        this.readService = readService;
        this.currency = props.prices().currency();
    }

    public PriceHistoryResponse getHistory(Long gameId, String range) {
        CatalogGame game = catalogRepository.findById(gameId)
                .orElseThrow(() -> new ResourceNotFoundException("Juego no encontrado"));
        String normalized = range == null ? "90d" : range.toLowerCase(Locale.ROOT);
        LocalDateTime since;
        if ("all".equals(normalized)) {
            since = LocalDateTime.of(1970, 1, 1, 0, 0);
        } else if (RANGES.containsKey(normalized)) {
            since = Times.nowUtc().minusDays(RANGES.get(normalized));
        } else {
            throw new BadRequestException("Rango no válido. Usa 7d, 30d, 90d, 1y o all");
        }

        List<PricePoint> points = pointRepository.findHistory(gameId, currency, since);
        Map<String, List<PriceHistoryResponse.Point>> byStore = new LinkedHashMap<>();
        Map<String, PricePoint> latestByStore = new HashMap<>();
        for (PricePoint p : points) {
            byStore.computeIfAbsent(p.getStoreKey(), k -> new ArrayList<>())
                    .add(new PriceHistoryResponse.Point(Times.utc(p.getRecordedAt()), p.getPrice(),
                            p.getRegularPrice(), p.getDiscountPercent(), p.getSource()));
            latestByStore.put(p.getStoreKey(), p);
        }
        List<PriceHistoryResponse.StoreSeries> series = byStore.entrySet().stream()
                .map(e -> {
                    PricePoint latest = latestByStore.get(e.getKey());
                    return new PriceHistoryResponse.StoreSeries(e.getKey(), latest.getStoreName(),
                            latest.getStoreType(), e.getValue());
                })
                .sorted(Comparator.comparing(PriceHistoryResponse.StoreSeries::storeName))
                .toList();

        List<PriceOffer> offers = readService.comparableOffers(gameId);
        PriceOffer best = offers.isEmpty() ? null : offers.get(0);
        RecordedStats recorded = readService.recordedStats(List.of(gameId)).get(gameId);

        BigDecimal periodLow = null;
        BigDecimal periodHigh = null;
        BigDecimal sum = BigDecimal.ZERO;
        LocalDateTime last = null;
        for (PricePoint p : points) {
            periodLow = periodLow == null || p.getPrice().compareTo(periodLow) < 0 ? p.getPrice() : periodLow;
            periodHigh = periodHigh == null || p.getPrice().compareTo(periodHigh) > 0 ? p.getPrice() : periodHigh;
            sum = sum.add(p.getPrice());
            last = last == null || p.getRecordedAt().isAfter(last) ? p.getRecordedAt() : last;
        }
        BigDecimal periodAvg = points.isEmpty() ? null
                : sum.divide(BigDecimal.valueOf(points.size()), 2, RoundingMode.HALF_UP);

        boolean globalComparable = game.getGlobalLowPrice() != null && currency.equalsIgnoreCase(game.getGlobalLowCurrency());
        BigDecimal current = best == null ? null : best.getPrice();
        BigDecimal recordedLow = recorded == null ? null : recorded.min();

        var stats = new PriceHistoryResponse.Stats(
                current,
                best == null ? null : best.getStoreName(),
                recordedLow,
                recorded == null ? null : Times.utc(recorded.minAt()),
                recorded == null ? null : recorded.max(),
                recorded == null ? null : recorded.avg(),
                recorded == null ? null : Times.utc(recorded.firstAt()),
                current != null && recordedLow != null ? current.subtract(recordedLow) : null,
                globalComparable ? game.getGlobalLowPrice() : null,
                globalComparable ? game.getGlobalLowSource() : null,
                periodLow, periodHigh, periodAvg,
                Times.utc(recorded != null && recorded.lastAt() != null ? recorded.lastAt() : last));
        return new PriceHistoryResponse(gameId, currency, normalized, series, stats);
    }
}
