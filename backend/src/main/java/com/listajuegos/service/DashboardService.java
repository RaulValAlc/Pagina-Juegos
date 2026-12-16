package com.listajuegos.service;

import com.listajuegos.dto.DashboardResponse;
import com.listajuegos.dto.GameResponse;
import com.listajuegos.enums.GameStatus;
import com.listajuegos.repository.LibraryEntryRepository;
import com.listajuegos.repository.WishlistItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final LibraryEntryRepository libraryRepository;
    private final WishlistItemRepository wishlistRepository;
    private final WishlistService wishlistService;
    private final NotificationService notificationService;

    @Transactional(readOnly = true)
    public DashboardResponse getDashboard(Long userId) {
        // Un único GROUP BY en lugar de una consulta COUNT por estado.
        Map<GameStatus, Long> counts = new EnumMap<>(GameStatus.class);
        for (GameStatus s : GameStatus.values()) {
            counts.put(s, 0L);
        }
        for (Object[] row : libraryRepository.countByStatus(userId)) {
            counts.put((GameStatus) row[0], ((Number) row[1]).longValue());
        }
        long total = counts.values().stream().mapToLong(Long::longValue).sum();
        Map<String, Long> statusCounts = new LinkedHashMap<>();
        counts.forEach((k, v) -> statusCounts.put(k.name(), v));

        List<GameResponse> recent = libraryRepository.findRecent(userId, PageRequest.of(0, 6))
                .stream().map(Mappers::toGameSummary).toList();
        List<GameResponse> topRated = libraryRepository.findTopRated(userId, PageRequest.of(0, 6))
                .stream().map(Mappers::toGameSummary).toList();

        return new DashboardResponse(
                total,
                counts.get(GameStatus.PLAYING),
                counts.get(GameStatus.PLAYED),
                counts.get(GameStatus.PENDING),
                counts.get(GameStatus.WISHED),
                counts.get(GameStatus.PURCHASED),
                counts.get(GameStatus.ABANDONED),
                statusCounts,
                wishlistRepository.countByUserId(userId),
                notificationService.unreadCount(userId),
                recent,
                topRated,
                wishlistService.featuredDeals(userId, 6));
    }
}
