package com.listajuegos.dto;

import com.listajuegos.enums.NotificationType;

import java.time.OffsetDateTime;

public record NotificationResponse(Long id, NotificationType type, String title, String message,
                                   Long catalogGameId, boolean read, OffsetDateTime createdAt) {
}
