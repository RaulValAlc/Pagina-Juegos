package com.listajuegos.service;

import com.listajuegos.dto.ReviewRequest;
import com.listajuegos.dto.ReviewResponse;
import com.listajuegos.entity.LibraryEntry;
import com.listajuegos.entity.Review;
import com.listajuegos.exception.BadRequestException;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.ReviewRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final GameService gameService;

    @Transactional(readOnly = true)
    public ReviewResponse get(Long gameId, Long userId) {
        return Mappers.toReview(reviewRepository.findByLibraryEntryIdAndUserId(gameId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Este juego no tiene reseña")));
    }

    /** Crea o actualiza la reseña (y sincroniza la puntuación del juego). */
    @Transactional
    public ReviewResponse save(Long gameId, ReviewRequest request, Long userId) {
        LibraryEntry entry = gameService.findOwned(gameId, userId);
        if (!entry.getStatus().allowsReview()) {
            throw new BadRequestException("Solo puedes reseñar juegos que estés jugando, hayas jugado o abandonado");
        }
        String opinion = request.opinion() == null || request.opinion().isBlank() ? null : request.opinion().trim();
        Review review = entry.getReview();
        if (review == null) {
            review = Review.builder().libraryEntry(entry).user(entry.getUser()).build();
            entry.setReview(review);
        }
        review.setRating(request.rating());
        review.setOpinion(opinion);
        entry.setPersonalRating(request.rating());
        return Mappers.toReview(reviewRepository.saveAndFlush(review));
    }

    @Transactional
    public void delete(Long gameId, Long userId) {
        LibraryEntry entry = gameService.findOwned(gameId, userId);
        Review review = entry.getReview();
        if (review == null) {
            throw new ResourceNotFoundException("Este juego no tiene reseña");
        }
        entry.setReview(null);
        entry.setPersonalRating(null);
        reviewRepository.delete(review);
    }
}
