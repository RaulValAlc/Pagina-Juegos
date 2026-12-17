package com.listajuegos.integration;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthIntegrationTest extends IntegrationTestBase {

    @Test
    void registerLoginMeAndLogout() throws Exception {
        TestUser user = registerUser();

        MvcResult login = mvc.perform(jsonBody(post("/api/auth/login"),
                        Map.of("username", user.username(), "password", "Secreta123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value(user.username()))
                .andExpect(jsonPath("$.user.password").doesNotExist())
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andReturn();
        String token = read(login).get("token").asText();

        // Sesión persistente: /me con el token devuelve el usuario.
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(user.username()));

        // Login también con el email (sin distinguir mayúsculas).
        mvc.perform(jsonBody(post("/api/auth/login"),
                        Map.of("username", user.username().toUpperCase() + "@EXAMPLE.COM", "password", "Secreta123")))
                .andExpect(status().isOk());

        mvc.perform(post("/api/auth/logout"))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
    }

    @Test
    void cookieSessionWorksAndRequiresCsrfHeaderForWrites() throws Exception {
        TestUser user = registerUser();
        Cookie cookie = new Cookie("lj_session", user.token());

        mvc.perform(get("/api/auth/me").cookie(cookie)).andExpect(status().isOk());

        var body = Map.of("name", "Juego manual", "status", "PENDING");
        mvc.perform(jsonBody(post("/api/games"), body).cookie(cookie))
                .andExpect(status().isForbidden());
        mvc.perform(jsonBody(post("/api/games"), body).cookie(cookie).header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isCreated());
    }

    @Test
    void wrongPasswordGivesClearMessageAndBruteForceIsBlocked() throws Exception {
        TestUser user = registerUser();
        for (int i = 0; i < 3; i++) {
            mvc.perform(jsonBody(post("/api/auth/login"), Map.of("username", user.username(), "password", "Mala1234")))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Usuario o contraseña incorrectos"));
        }
        mvc.perform(jsonBody(post("/api/auth/login"), Map.of("username", user.username(), "password", "Secreta123")))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void unknownUserGetsSameMessage() throws Exception {
        mvc.perform(jsonBody(post("/api/auth/login"), Map.of("username", "nadie", "password", "Secreta123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Usuario o contraseña incorrectos"));
    }

    @Test
    void registrationValidationAndDuplicates() throws Exception {
        mvc.perform(jsonBody(post("/api/auth/register"),
                        Map.of("username", "ab", "email", "no-es-email", "password", "corta")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists());

        TestUser user = registerUser();
        mvc.perform(jsonBody(post("/api/auth/register"),
                        Map.of("username", user.username().toUpperCase(), "email", "otro@example.com", "password", "Secreta123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("El nombre de usuario ya está en uso"));
    }

    @Test
    void protectedEndpointsReturn401WithoutOrWithInvalidToken() throws Exception {
        mvc.perform(get("/api/games")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").exists());
        mvc.perform(get("/api/dashboard").header("Authorization", "Bearer token.invalido.x"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.firma-falsa"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthIsPublic() throws Exception {
        MvcResult r = mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andReturn();
        assertThat(r.getResponse().getContentAsString()).contains("UP");
    }

    @Test
    void priceCronEndpointIsHiddenWithoutToken() throws Exception {
        mvc.perform(post("/api/internal/refresh-prices").header("X-Cron-Token", "lo-que-sea"))
                .andExpect(status().isNotFound());
    }
}
