package com.listajuegos.dto;

import java.time.OffsetDateTime;

public record ReviewResponse(Long id, Integer rating, String opinion, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
}
