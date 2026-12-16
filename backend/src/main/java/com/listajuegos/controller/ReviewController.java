package com.listajuegos.controller;

import com.listajuegos.dto.ReviewRequest;
import com.listajuegos.dto.ReviewResponse;
import com.listajuegos.security.AuthenticatedUser;
import com.listajuegos.service.ReviewService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/games/{gameId}/reviews")
@RequiredArgsConstructor
@Tag(name = "Reseñas")
public class ReviewController {

    private final ReviewService reviewService;

    @GetMapping
    public ReviewResponse get(@PathVariable Long gameId, @AuthenticationPrincipal AuthenticatedUser user) {
        return reviewService.get(gameId, user.id());
    }

    @PostMapping
    public ReviewResponse create(@PathVariable Long gameId, @Valid @RequestBody ReviewRequest request,
                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return reviewService.save(gameId, request, user.id());
    }

    @PutMapping
    public ReviewResponse update(@PathVariable Long gameId, @Valid @RequestBody ReviewRequest request,
                                 @AuthenticationPrincipal AuthenticatedUser user) {
        return reviewService.save(gameId, request, user.id());
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(@PathVariable Long gameId, @AuthenticationPrincipal AuthenticatedUser user) {
        reviewService.delete(gameId, user.id());
        return ResponseEntity.noContent().build();
    }
}
