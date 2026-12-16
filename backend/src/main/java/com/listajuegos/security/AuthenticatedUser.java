package com.listajuegos.security;

import java.security.Principal;

/** Usuario autenticado extraído del JWT. Se inyecta en los controladores con @AuthenticationPrincipal. */
public record AuthenticatedUser(Long id, String username) implements Principal {
    @Override
    public String getName() {
        return username;
    }
}
