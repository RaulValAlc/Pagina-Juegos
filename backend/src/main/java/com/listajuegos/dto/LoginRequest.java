package com.listajuegos.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code username} admite el nombre de usuario o el email. */
public record LoginRequest(
        @NotBlank(message = "Introduce tu usuario o email") @Size(max = 100) String username,
        @NotBlank(message = "Introduce tu contraseña") @Size(max = 200) String password
) {
}
