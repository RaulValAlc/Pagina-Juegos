package com.listajuegos.controller;

import com.listajuegos.dto.AddGameRequest;
import com.listajuegos.dto.GameResponse;
import com.listajuegos.dto.LibraryFiltersResponse;
import com.listajuegos.dto.UpdateGameRequest;
import com.listajuegos.enums.GameStatus;
import com.listajuegos.exception.BadRequestException;
import com.listajuegos.security.AuthenticatedUser;
import com.listajuegos.service.GameService;
import com.listajuegos.service.LibraryFilter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

@RestController
@RequestMapping("/api/games")
@RequiredArgsConstructor
@Tag(name = "Biblioteca")
public class GameController {

    private final GameService gameService;

    @GetMapping
    @Operation(summary = "Listar la biblioteca con filtros combinables, orden y paginación",
            description = "status admite varios valores separados por comas. sort: recent, updated, name, rating, release, globalRating, hours")
    public Page<GameResponse> list(@RequestParam(required = false) String status,
                                   @RequestParam(required = false) String search,
                                   @RequestParam(required = false) String genre,
                                   @RequestParam(required = false) String platform,
                                   @RequestParam(required = false) Integer minRating,
                                   @RequestParam(required = false) Boolean reviewed,
                                   @RequestParam(defaultValue = "recent") String sort,
                                   @RequestParam(defaultValue = "0") int page,
                                   @RequestParam(defaultValue = "24") int size,
                                   @AuthenticationPrincipal AuthenticatedUser user) {
        if (minRating != null && (minRating < 1 || minRating > 5)) {
            throw new BadRequestException("minRating debe estar entre 1 y 5");
        }
        LibraryFilter filter = new LibraryFilter(parseStatuses(status), search, genre, platform, minRating, reviewed);
        return gameService.list(user.id(), filter, sort, page, size);
    }

    @GetMapping("/filters")
    @Operation(summary = "Géneros y plataformas presentes en la biblioteca (para los filtros)")
    public LibraryFiltersResponse filters(@AuthenticationPrincipal AuthenticatedUser user) {
        return gameService.filters(user.id());
    }

    @GetMapping("/{id}")
    public GameResponse get(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return gameService.get(id, user.id());
    }

    @PostMapping
    @Operation(summary = "Añadir un juego (normalmente a partir de su rawgId)")
    public ResponseEntity<GameResponse> add(@Valid @RequestBody AddGameRequest request,
                                            @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(gameService.add(request, user.id()));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar los datos personales del juego")
    public GameResponse update(@PathVariable Long id, @Valid @RequestBody UpdateGameRequest request,
                               @AuthenticationPrincipal AuthenticatedUser user) {
        return gameService.update(id, request, user.id());
    }

    @PatchMapping("/{id}/status")
    public GameResponse updateStatus(@PathVariable Long id, @RequestParam GameStatus status,
                                     @AuthenticationPrincipal AuthenticatedUser user) {
        return gameService.updateStatus(id, status, user.id());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        gameService.delete(id, user.id());
        return ResponseEntity.noContent().build();
    }

    private static Set<GameStatus> parseStatuses(String raw) {
        if (raw == null || raw.isBlank() || raw.equalsIgnoreCase("ALL")) {
            return Set.of();
        }
        try {
            Set<GameStatus> set = EnumSet.noneOf(GameStatus.class);
            Arrays.stream(raw.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                    .forEach(s -> set.add(GameStatus.valueOf(s.toUpperCase(Locale.ROOT))));
            return set;
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Estado no válido: " + raw);
        }
    }
}
