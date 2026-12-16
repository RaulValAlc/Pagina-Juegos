package com.listajuegos.dto;

import java.util.List;
import java.util.Map;

public record DashboardResponse(
        long totalGames,
        long playingGames,
        long playedGames,
        long pendingGames,
        long wishedGames,
        long purchasedGames,
        long abandonedGames,
        Map<String, Long> statusCounts,
        long wishlistCount,
        long unreadNotifications,
        List<GameResponse> recentGames,
        List<GameResponse> topRated,
        List<WishlistItemResponse> featuredDeals
) {
}
