package com.listajuegos.service;

import com.listajuegos.dto.*;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.entity.User;
import com.listajuegos.entity.WishlistItem;
import com.listajuegos.enums.DealStatus;
import com.listajuegos.enums.GameStatus;
import com.listajuegos.exception.ConflictException;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.LibraryEntryRepository;
import com.listajuegos.repository.UserRepository;
import com.listajuegos.repository.WishlistItemRepository;
import com.listajuegos.service.pricing.PlatformSupport;
import com.listajuegos.service.pricing.PriceReadService;
import com.listajuegos.service.pricing.PriceService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.*;
import java.util.function.Function;

@Service
public class WishlistService {

    /** Prioridad de cada estado para el orden "cercanía al mínimo" y las ofertas destacadas. */
    private static final Map<DealStatus, Integer> DEAL_PRIORITY = Map.of(
            DealStatus.NEW_LOW, 0, DealStatus.AT_LOW, 1, DealStatus.NEAR_LOW, 2, DealStatus.NO_HISTORY, 3,
            DealStatus.ABOVE_LOW, 4, DealStatus.NO_PRICE, 5, DealStatus.UNSUPPORTED_PLATFORM, 6);

    private final WishlistItemRepository wishlistRepository;
    private final UserRepository userRepository;
    private final LibraryEntryRepository libraryRepository;
    private final CatalogService catalogService;
    private final GameService gameService;
    private final PriceReadService priceReadService;
    private final PriceService priceService;
    private final TransactionTemplate tx;

    public WishlistService(WishlistItemRepository wishlistRepository, UserRepository userRepository,
                           LibraryEntryRepository libraryRepository, CatalogService catalogService,
                           GameService gameService, PriceReadService priceReadService, PriceService priceService,
                           TransactionTemplate tx) {
        this.wishlistRepository = wishlistRepository;
        this.userRepository = userRepository;
        this.libraryRepository = libraryRepository;
        this.catalogService = catalogService;
        this.gameService = gameService;
        this.priceReadService = priceReadService;
        this.priceService = priceService;
        this.tx = tx;
    }

    @Transactional(readOnly = true)
    public List<WishlistItemResponse> list(Long userId, String sort) {
        List<WishlistItem> items = wishlistRepository.findAllForUser(userId);
        List<WishlistItemResponse> responses = toResponses(items);
        return sorted(responses, sort);
    }

    @Transactional(readOnly = true)
    public Optional<WishlistItemResponse> findByCatalogGame(Long catalogGameId, Long userId) {
        return wishlistRepository.findByUserAndCatalogGame(userId, catalogGameId)
                .map(item -> toResponses(List.of(item)).get(0));
    }

    /** Ofertas destacadas para el dashboard: mínimos registrados, precios objetivo alcanzados y grandes descuentos. */
    @Transactional(readOnly = true)
    public List<WishlistItemResponse> featuredDeals(Long userId, int limit) {
        return toResponses(wishlistRepository.findAllForUser(userId)).stream()
                .filter(w -> w.pricing() != null && w.pricing().bestOffer() != null && w.priceComparable())
                .filter(w -> w.targetReached()
                        || Set.of(DealStatus.NEW_LOW, DealStatus.AT_LOW, DealStatus.NEAR_LOW).contains(w.pricing().dealStatus())
                        || Optional.ofNullable(w.pricing().bestOffer().discountPercent()).orElse(0) >= 50)
                .sorted(Comparator.comparing((WishlistItemResponse w) -> w.targetReached() ? 0 : 1)
                        .thenComparing(w -> DEAL_PRIORITY.get(w.pricing().dealStatus()))
                        .thenComparing(w -> -Optional.ofNullable(w.pricing().bestOffer().discountPercent()).orElse(0)))
                .limit(limit)
                .toList();
    }

    public WishlistItemResponse add(AddWishlistRequest request, Long userId) {
        CatalogGame catalog = catalogService.resolve(request.catalogGameId(), request.rawgId(), request.name());
        WishlistItemResponse response = tx.execute(status -> {
            if (wishlistRepository.existsByUserIdAndCatalogGameId(userId, catalog.getId())) {
                throw new ConflictException("«" + catalog.getName() + "» ya está en tu wishlist");
            }
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
            WishlistItem item = WishlistItem.builder()
                    .user(user)
                    .catalogGame(catalog)
                    .platform(defaultPlatform(request.platform(), catalog))
                    .targetPrice(request.targetPrice())
                    .build();
            wishlistRepository.saveAndFlush(item);
            return toResponses(List.of(item)).get(0);
        });
        if (catalog.getPricesUpdatedAt() == null) {
            priceService.refreshAsync(catalog.getId());
        }
        return response;
    }

    @Transactional
    public WishlistItemResponse update(Long id, UpdateWishlistRequest request, Long userId) {
        WishlistItem item = findOwned(id, userId);
        if (request.platform() != null && !request.platform().isBlank()) {
            item.setPlatform(request.platform().trim());
        }
        BigDecimal target = request.targetPrice();
        if (!Objects.equals(target, item.getTargetPrice())) {
            item.setTargetPrice(target);
            item.setTargetNotifiedAt(null);
        }
        return toResponses(List.of(item)).get(0);
    }

    @Transactional
    public void remove(Long id, Long userId) {
        wishlistRepository.delete(findOwned(id, userId));
    }

    /** Marca el juego como comprado: lo añade a la biblioteca y lo quita de la wishlist. */
    public GameResponse purchase(Long id, Long userId) {
        WishlistItem item = tx.execute(s -> findOwned(id, userId));
        Long catalogId = item.getCatalogGame().getId();
        GameResponse game = libraryRepository.existsByUserIdAndCatalogGameId(userId, catalogId)
                ? gameService.findByCatalogGame(catalogId, userId).orElseThrow()
                : gameService.add(new AddGameRequest(null, catalogId, null, item.getPlatform(),
                GameStatus.PURCHASED, null), userId);
        tx.executeWithoutResult(s -> wishlistRepository.findOwned(id, userId).ifPresent(wishlistRepository::delete));
        return game;
    }

    private WishlistItem findOwned(Long id, Long userId) {
        return wishlistRepository.findOwned(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Juego no encontrado en tu wishlist"));
    }

    private List<WishlistItemResponse> toResponses(List<WishlistItem> items) {
        Map<Long, PriceSummary> summaries = priceReadService.summarize(
                items.stream().map(WishlistItem::getCatalogGame).distinct().toList());
        List<WishlistItemResponse> responses = new ArrayList<>();
        for (WishlistItem item : items) {
            CatalogGame c = item.getCatalogGame();
            boolean comparable = PlatformSupport.isPriceComparable(item.getPlatform());
            PriceSummary pricing = summaries.get(c.getId());
            if (!comparable && pricing != null) {
                pricing = new PriceSummary(pricing.currency(), null, null, pricing.recordedLow(), pricing.recordedLowAt(),
                        pricing.recordedHigh(), pricing.recordedAverage(), pricing.recordedSince(), null, null,
                        pricing.globalLow(), pricing.globalLowSource(), DealStatus.UNSUPPORTED_PLATFORM,
                        pricing.pricesUpdatedAt());
            }
            BigDecimal best = pricing == null || pricing.bestOffer() == null ? null : pricing.bestOffer().price();
            boolean targetReached = comparable && best != null && item.getTargetPrice() != null
                    && best.compareTo(item.getTargetPrice()) <= 0;
            responses.add(new WishlistItemResponse(item.getId(), c.getId(), c.getRawgId(), c.getName(), c.getCoverUrl(),
                    c.getReleaseDate(), item.getPlatform(), item.getTargetPrice(), targetReached, comparable, pricing,
                    Times.utc(item.getCreatedAt())));
        }
        return responses;
    }

    private static List<WishlistItemResponse> sorted(List<WishlistItemResponse> list, String sort) {
        Function<WishlistItemResponse, BigDecimal> bestPrice =
                w -> w.pricing() == null || w.pricing().bestOffer() == null ? null : w.pricing().bestOffer().price();
        Comparator<WishlistItemResponse> comparator = switch (sort == null ? "added" : sort) {
            case "price" -> Comparator.comparing(bestPrice, Comparator.nullsLast(Comparator.naturalOrder()));
            case "discount" -> Comparator.comparing((WishlistItemResponse w) -> w.pricing() == null
                    || w.pricing().bestOffer() == null || w.pricing().bestOffer().discountPercent() == null
                    ? -1 : w.pricing().bestOffer().discountPercent()).reversed();
            case "proximity" -> Comparator.comparing((WishlistItemResponse w) -> w.pricing() == null ? 99
                            : DEAL_PRIORITY.get(w.pricing().dealStatus()))
                    .thenComparing(w -> w.pricing() == null || w.pricing().diffFromRecordedLowPercent() == null
                            ? Integer.MAX_VALUE : w.pricing().diffFromRecordedLowPercent());
            case "name" -> Comparator.comparing(WishlistItemResponse::name, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparing(WishlistItemResponse::createdAt,
                    Comparator.nullsLast(Comparator.reverseOrder()));
        };
        return list.stream().sorted(comparator).toList();
    }

    private static String defaultPlatform(String requested, CatalogGame catalog) {
        if (requested != null && !requested.isBlank()) {
            return requested.trim();
        }
        List<String> platforms = Mappers.splitList(catalog.getPlatforms());
        if (platforms.isEmpty() || platforms.stream().anyMatch(p -> p.equalsIgnoreCase("PC"))) {
            return "PC";
        }
        return platforms.get(0);
    }
}
