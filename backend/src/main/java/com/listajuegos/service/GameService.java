package com.listajuegos.service;

import com.listajuegos.dto.*;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.entity.LibraryEntry;
import com.listajuegos.entity.Review;
import com.listajuegos.entity.User;
import com.listajuegos.enums.GameStatus;
import com.listajuegos.exception.ConflictException;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.LibraryEntryRepository;
import com.listajuegos.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;

/** Biblioteca personal. Todas las operaciones filtran por el usuario autenticado. */
@Service
public class GameService {

    public static final int MAX_PAGE_SIZE = 48;

    private final LibraryEntryRepository libraryRepository;
    private final UserRepository userRepository;
    private final CatalogService catalogService;
    private final TransactionTemplate tx;

    public GameService(LibraryEntryRepository libraryRepository, UserRepository userRepository,
                       CatalogService catalogService, TransactionTemplate tx) {
        this.libraryRepository = libraryRepository;
        this.userRepository = userRepository;
        this.catalogService = catalogService;
        this.tx = tx;
    }

    @Transactional(readOnly = true)
    public Page<GameResponse> list(Long userId, LibraryFilter filter, String sort, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), MAX_PAGE_SIZE), toSort(sort));
        return libraryRepository.findAll(LibrarySpecifications.forUser(userId, filter), pageable).map(Mappers::toGame);
    }

    @Transactional(readOnly = true)
    public LibraryFiltersResponse filters(Long userId) {
        TreeSet<String> genres = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        libraryRepository.findGenreStrings(userId).forEach(g -> genres.addAll(Mappers.splitList(g)));
        TreeSet<String> platforms = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        platforms.addAll(libraryRepository.findDistinctPlatforms(userId));
        return new LibraryFiltersResponse(List.copyOf(genres), List.copyOf(platforms));
    }

    @Transactional(readOnly = true)
    public GameResponse get(Long id, Long userId) {
        return Mappers.toGame(findOwned(id, userId));
    }

    @Transactional(readOnly = true)
    public Optional<GameResponse> findByCatalogGame(Long catalogGameId, Long userId) {
        return libraryRepository.findByUserAndCatalogGame(userId, catalogGameId).map(Mappers::toGame);
    }

    /** Resuelve primero el juego del catálogo (puede llamar a RAWG) y después crea la entrada. */
    public GameResponse add(AddGameRequest request, Long userId) {
        CatalogGame catalog = catalogService.resolve(request.catalogGameId(), request.rawgId(), request.name());
        return tx.execute(status -> {
            if (libraryRepository.existsByUserIdAndCatalogGameId(userId, catalog.getId())) {
                throw new ConflictException("«" + catalog.getName() + "» ya está en tu biblioteca");
            }
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
            LibraryEntry entry = LibraryEntry.builder()
                    .user(user)
                    .catalogGame(catalog)
                    .platform(clean(request.platform()))
                    .status(request.status())
                    .personalRating(request.personalRating())
                    .build();
            return Mappers.toGame(libraryRepository.saveAndFlush(entry));
        });
    }

    @Transactional
    public GameResponse update(Long id, UpdateGameRequest request, Long userId) {
        LibraryEntry entry = findOwned(id, userId);
        entry.setPlatform(clean(request.platform()));
        entry.setStatus(request.status());
        entry.setHoursPlayed(request.hoursPlayed());
        entry.setStartedOn(request.startedOn());
        entry.setFinishedOn(request.finishedOn());
        applyRating(entry, request.personalRating());
        return Mappers.toGame(entry);
    }

    @Transactional
    public GameResponse updateStatus(Long id, GameStatus status, Long userId) {
        LibraryEntry entry = findOwned(id, userId);
        entry.setStatus(status);
        return Mappers.toGame(entry);
    }

    @Transactional
    public void delete(Long id, Long userId) {
        libraryRepository.delete(findOwned(id, userId));
    }

    LibraryEntry findOwned(Long id, Long userId) {
        // Si el juego existe pero es de otro usuario se responde 404 (no se revela su existencia).
        return libraryRepository.findOwned(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Juego no encontrado en tu biblioteca"));
    }

    /** La puntuación y la reseña están sincronizadas: si hay reseña, su nota manda. */
    private void applyRating(LibraryEntry entry, Integer rating) {
        Review review = entry.getReview();
        if (review != null) {
            if (rating != null) {
                review.setRating(rating);
                entry.setPersonalRating(rating);
            } else {
                entry.setPersonalRating(review.getRating());
            }
        } else {
            entry.setPersonalRating(rating);
        }
    }

    static Sort toSort(String sort) {
        if (sort == null) {
            sort = "recent";
        }
        return switch (sort) {
            case "name" -> Sort.by(Sort.Order.asc("catalogGame.name"));
            case "rating" -> Sort.by(Sort.Order.desc("personalRating").nullsLast(), Sort.Order.asc("catalogGame.name"));
            case "release" -> Sort.by(Sort.Order.desc("catalogGame.releaseDate").nullsLast(), Sort.Order.asc("catalogGame.name"));
            case "globalRating" -> Sort.by(Sort.Order.desc("catalogGame.rating").nullsLast(), Sort.Order.asc("catalogGame.name"));
            case "updated" -> Sort.by(Sort.Order.desc("updatedAt"), Sort.Order.desc("id"));
            case "hours" -> Sort.by(Sort.Order.desc("hoursPlayed").nullsLast(), Sort.Order.asc("catalogGame.name"));
            default -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        };
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
