package com.listajuegos.dto;

import java.time.OffsetDateTime;

/**
 * El navegador recibe el JWT en una cookie HttpOnly; {@code token} se incluye para clientes
 * de la API (Swagger, scripts) que prefieran la cabecera Authorization.
 */
public record AuthResponse(UserResponse user, String token, OffsetDateTime expiresAt) {
}
