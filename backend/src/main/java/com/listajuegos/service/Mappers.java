package com.listajuegos.service;

import com.listajuegos.dto.*;
import com.listajuegos.entity.*;

import java.util.Arrays;
import java.util.List;

/** Conversión de entidades a DTO (sin lógica de negocio). */
public final class Mappers {
    private Mappers() {
    }

    public static List<String> splitList(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()).distinct().toList();
    }

    public static String joinList(List<String> values, int maxLength) {
        if (values == null || values.isEmpty()) {
            return null;
        }
        String joined = String.join(", ", values.stream().filter(v -> v != null && !v.isBlank()).distinct().toList());
        if (joined.isEmpty()) {
            return null;
        }
        return joined.length() <= maxLength ? joined : joined.substring(0, joined.lastIndexOf(',', maxLength - 1) > 0
                ? joined.lastIndexOf(',', maxLength - 1) : maxLength);
    }

    public static UserResponse toUser(User u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getEmail(), Times.utc(u.getCreatedAt()));
    }

    public static ReviewResponse toReview(Review r) {
        if (r == null) {
            return null;
        }
        return new ReviewResponse(r.getId(), r.getRating(), r.getOpinion(), Times.utc(r.getCreatedAt()),
                Times.utc(r.getUpdatedAt()));
    }

    public static GameResponse toGame(LibraryEntry e) {
        CatalogGame c = e.getCatalogGame();
        return new GameResponse(
                e.getId(), c.getId(), c.getRawgId(), c.getName(), c.getCoverUrl(), c.getReleaseDate(),
                splitList(c.getGenres()), c.getRating(), c.getMetacritic(),
                e.getPlatform(), e.getStatus(), e.getPersonalRating(), e.getHoursPlayed(),
                e.getStartedOn(), e.getFinishedOn(), toReview(e.getReview()),
                Times.utc(e.getCreatedAt()), Times.utc(e.getUpdatedAt()));
    }

    /** Versión ligera sin reseña (listados del dashboard) para no cargar relaciones innecesarias. */
    public static GameResponse toGameSummary(LibraryEntry e) {
        CatalogGame c = e.getCatalogGame();
        return new GameResponse(
                e.getId(), c.getId(), c.getRawgId(), c.getName(), c.getCoverUrl(), c.getReleaseDate(),
                splitList(c.getGenres()), c.getRating(), c.getMetacritic(),
                e.getPlatform(), e.getStatus(), e.getPersonalRating(), e.getHoursPlayed(),
                e.getStartedOn(), e.getFinishedOn(), null,
                Times.utc(e.getCreatedAt()), Times.utc(e.getUpdatedAt()));
    }

    public static CatalogGameResponse toCatalog(CatalogGame c) {
        return new CatalogGameResponse(c.getId(), c.getRawgId(), c.getSlug(), c.getName(), c.getDescription(),
                c.getCoverUrl(), c.getReleaseDate(), c.getRating(), c.getMetacritic(),
                splitList(c.getGenres()), splitList(c.getDevelopers()), splitList(c.getPublishers()),
                splitList(c.getPlatforms()), c.getWebsite(), c.getSteamAppId());
    }

    public static RankingResponse toRanking(Ranking r) {
        LibraryEntry e = r.getLibraryEntry();
        return new RankingResponse(r.getId(), r.getListName(), r.getPosition(), e.getId(),
                e.getCatalogGame().getId(), e.getCatalogGame().getName(), e.getCatalogGame().getCoverUrl(),
                e.getPersonalRating());
    }

    public static NotificationResponse toNotification(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getCatalogGameId(),
                n.getReadAt() != null, Times.utc(n.getCreatedAt()));
    }
}
