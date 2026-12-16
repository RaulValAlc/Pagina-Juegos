package com.listajuegos.service;

import com.listajuegos.dto.CatalogSearchResult;
import com.listajuegos.dto.Times;
import com.listajuegos.entity.CatalogGame;
import com.listajuegos.exception.BadRequestException;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.CatalogGameRepository;
import com.listajuegos.repository.LibraryEntryRepository;
import com.listajuegos.repository.WishlistItemRepository;
import com.listajuegos.service.external.rawg.RawgClient;
import com.listajuegos.service.external.rawg.RawgModels;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Catálogo global: búsqueda en RAWG y alta/enriquecimiento de juegos del catálogo.
 * Un mismo juego de RAWG se guarda una sola vez y lo comparten todos los usuarios.
 */
@Service
public class CatalogService {

    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);
    private static final int MIN_QUERY = 2;
    private static final int MAX_QUERY = 100;

    private final RawgClient rawgClient;
    private final CatalogGameRepository catalogRepository;
    private final LibraryEntryRepository libraryRepository;
    private final WishlistItemRepository wishlistRepository;
    private final TransactionTemplate tx;

    public CatalogService(RawgClient rawgClient, CatalogGameRepository catalogRepository,
                          LibraryEntryRepository libraryRepository, WishlistItemRepository wishlistRepository,
                          TransactionTemplate tx) {
        this.rawgClient = rawgClient;
        this.catalogRepository = catalogRepository;
        this.libraryRepository = libraryRepository;
        this.wishlistRepository = wishlistRepository;
        this.tx = tx;
    }

    public boolean searchAvailable() {
        return rawgClient.isConfigured();
    }

    public List<CatalogSearchResult> search(String rawQuery, Long userId) {
        String query = normalizeQuery(rawQuery);
        if (query.length() < MIN_QUERY) {
            throw new BadRequestException("Escribe al menos " + MIN_QUERY + " caracteres");
        }
        List<RawgModels.Game> games = rawgClient.search(query);
        Set<Integer> ids = new HashSet<>();
        games.forEach(g -> ids.add(g.id()));
        Set<Integer> inLibrary = ids.isEmpty() ? Set.of() : new HashSet<>(libraryRepository.findOwnedRawgIds(userId, ids));
        Set<Integer> inWishlist = ids.isEmpty() ? Set.of() : new HashSet<>(wishlistRepository.findOwnedRawgIds(userId, ids));

        return games.stream()
                .filter(g -> g.id() != null && g.name() != null)
                .map(g -> {
                    LocalDate released = parseDate(g.released());
                    return new CatalogSearchResult(
                            g.id(), g.name(), g.released(), released == null ? null : released.getYear(),
                            g.backgroundImage(), platformNames(g.platforms()), names(g.genres()),
                            g.rating(), g.metacritic(), inLibrary.contains(g.id()), inWishlist.contains(g.id()));
                })
                .toList();
    }

    /**
     * Devuelve el juego del catálogo correspondiente a la petición: por id de catálogo, por id de
     * RAWG (creándolo con todos sus datos si no existe) o, como último recurso, un alta manual.
     * No es transaccional a propósito: si dos usuarios añaden a la vez el mismo juego, la
     * restricción UNIQUE(rawg_id) resuelve la carrera sin romper la transacción del llamador.
     */
    public CatalogGame resolve(Long catalogGameId, Integer rawgId, String manualName) {
        if (catalogGameId != null) {
            return catalogRepository.findById(catalogGameId)
                    .orElseThrow(() -> new ResourceNotFoundException("Juego no encontrado en el catálogo"));
        }
        if (rawgId != null) {
            Optional<CatalogGame> existing = catalogRepository.findByRawgId(rawgId);
            if (existing.isPresent()) {
                return existing.get();
            }
            RawgModels.GameDetails details = rawgClient.details(rawgId);
            CatalogGame game = new CatalogGame();
            game.setRawgId(rawgId);
            applyDetails(game, details);
            try {
                return tx.execute(status -> catalogRepository.saveAndFlush(game));
            } catch (DataIntegrityViolationException e) {
                return catalogRepository.findByRawgId(rawgId).orElseThrow(() -> e);
            }
        }
        String name = manualName == null ? "" : manualName.trim().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            throw new BadRequestException("Indica el nombre del juego");
        }
        CatalogGame manual = CatalogGame.builder().name(name).build();
        return tx.execute(status -> catalogRepository.save(manual));
    }

    /** Completa la descripción y demás datos desde RAWG si aún no se habían descargado. */
    public CatalogGame ensureDetails(CatalogGame game) {
        if (game.getRawgId() == null || game.getDetailsFetchedAt() != null || !rawgClient.isConfigured()) {
            return game;
        }
        try {
            RawgModels.GameDetails details = rawgClient.details(game.getRawgId());
            return tx.execute(status -> {
                CatalogGame managed = catalogRepository.findById(game.getId()).orElseThrow();
                applyDetails(managed, details);
                return managed;
            });
        } catch (Exception e) {
            log.warn("No se pudieron completar los datos del juego {} desde RAWG: {}", game.getId(), e.getMessage());
            return game;
        }
    }

    public CatalogGame get(Long id) {
        return catalogRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Juego no encontrado"));
    }

    void applyDetails(CatalogGame game, RawgModels.GameDetails d) {
        if (d == null) {
            throw new ResourceNotFoundException("Juego no encontrado en RAWG");
        }
        game.setName(d.name() != null ? truncate(d.name(), 255) : game.getName());
        game.setSlug(truncate(d.slug(), 255));
        game.setDescription(d.descriptionRaw() == null ? game.getDescription() : truncate(d.descriptionRaw().trim(), 20_000));
        if (d.backgroundImage() != null) {
            game.setCoverUrl(truncate(d.backgroundImage(), 1000));
        }
        game.setReleaseDate(parseDate(d.released()));
        game.setRating(d.rating());
        game.setMetacritic(d.metacritic());
        game.setGenres(Mappers.joinList(names(d.genres()), 500));
        game.setDevelopers(Mappers.joinList(names(d.developers()), 500));
        game.setPublishers(Mappers.joinList(names(d.publishers()), 500));
        game.setPlatforms(Mappers.joinList(platformNames(d.platforms()), 1000));
        game.setWebsite(d.website() == null || d.website().isBlank() ? null : truncate(d.website(), 1000));
        game.setDetailsFetchedAt(Times.nowUtc());
    }

    static String normalizeQuery(String raw) {
        if (raw == null) {
            return "";
        }
        String q = raw.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        return q.length() > MAX_QUERY ? q.substring(0, MAX_QUERY) : q;
    }

    private static List<String> names(List<RawgModels.Named> list) {
        return list == null ? List.of() : list.stream().map(RawgModels.Named::name).filter(Objects::nonNull).toList();
    }

    private static List<String> platformNames(List<RawgModels.PlatformEntry> list) {
        return list == null ? List.of() : list.stream()
                .map(RawgModels.PlatformEntry::platform).filter(Objects::nonNull)
                .map(RawgModels.Named::name).filter(Objects::nonNull).toList();
    }

    private static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
