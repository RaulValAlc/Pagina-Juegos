package com.listajuegos.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LibraryIntegrationTest extends IntegrationTestBase {

    private long addGame(TestUser user, String name, String platform, String status) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("name", name);
        body.put("platform", platform);
        body.put("status", status);
        JsonNode node = read(mvc.perform(auth(jsonBody(post("/api/games"), body), user))
                .andExpect(status().isCreated()).andReturn());
        return node.get("id").asLong();
    }

    @Test
    void usersCannotSeeOrModifyOtherUsersGames() throws Exception {
        TestUser alice = registerUser();
        TestUser bob = registerUser();
        long gameId = addGame(alice, "Secreto de Alice", "PC", "PLAYED");

        mvc.perform(auth(get("/api/games/" + gameId), bob)).andExpect(status().isNotFound());
        mvc.perform(auth(jsonBody(put("/api/games/" + gameId), Map.of("status", "ABANDONED")), bob))
                .andExpect(status().isNotFound());
        mvc.perform(auth(patch("/api/games/" + gameId + "/status").param("status", "PENDING"), bob))
                .andExpect(status().isNotFound());
        mvc.perform(auth(jsonBody(post("/api/games/" + gameId + "/reviews"), Map.of("rating", 1)), bob))
                .andExpect(status().isNotFound());
        mvc.perform(auth(jsonBody(post("/api/rankings"), Map.of("listName", "Top", "gameId", gameId)), bob))
                .andExpect(status().isNotFound());
        mvc.perform(auth(delete("/api/games/" + gameId), bob)).andExpect(status().isNotFound());

        mvc.perform(auth(get("/api/games"), bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(0));
        // El juego de Alice sigue intacto.
        mvc.perform(auth(get("/api/games/" + gameId), alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLAYED"));
    }

    @Test
    void crudReviewsDuplicatesAndCombinedFilters() throws Exception {
        TestUser user = registerUser();
        long zelda = addGame(user, "Aventura Alta", "Switch", "PLAYED");
        long racing = addGame(user, "Carreras Rápidas", "PC", "PENDING");
        addGame(user, "Aventura Menor", "PC", "PLAYED");

        // Duplicado -> 409
        mvc.perform(auth(jsonBody(post("/api/games"), Map.of("name", "x", "status", "PENDING", "catalogGameId",
                        read(mvc.perform(auth(get("/api/games/" + zelda), user)).andReturn()).get("catalogGameId").asLong())), user))
                .andExpect(status().isConflict());

        // Editar datos personales
        mvc.perform(auth(jsonBody(put("/api/games/" + racing), Map.of(
                        "status", "PLAYING", "platform", "PC", "hoursPlayed", 12, "personalRating", 4)), user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PLAYING"))
                .andExpect(jsonPath("$.hoursPlayed").value(12));

        // Validación de fechas
        mvc.perform(auth(jsonBody(put("/api/games/" + racing), Map.of(
                        "status", "PLAYING", "startedOn", "2024-05-10", "finishedOn", "2024-01-01")), user))
                .andExpect(status().isBadRequest());

        // Reseña: crear, editar y comprobar sincronización de la puntuación
        mvc.perform(auth(jsonBody(post("/api/games/" + zelda + "/reviews"), Map.of("rating", 5, "opinion", "Obra maestra")), user))
                .andExpect(status().isOk());
        mvc.perform(auth(jsonBody(put("/api/games/" + zelda + "/reviews"), Map.of("rating", 4, "opinion", "Muy bueno")), user))
                .andExpect(status().isOk());
        mvc.perform(auth(get("/api/games/" + zelda), user))
                .andExpect(jsonPath("$.personalRating").value(4))
                .andExpect(jsonPath("$.review.opinion").value("Muy bueno"));

        // No se puede reseñar un juego pendiente
        long pending = addGame(user, "Pendiente", "PC", "PENDING");
        mvc.perform(auth(jsonBody(post("/api/games/" + pending + "/reviews"), Map.of("rating", 3)), user))
                .andExpect(status().isBadRequest());

        // Filtros combinados: estado + búsqueda + plataforma
        mvc.perform(auth(get("/api/games").param("status", "PLAYED").param("search", "aventura").param("platform", "pc"), user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Aventura Menor"));
        // Varios estados a la vez + puntuación mínima
        mvc.perform(auth(get("/api/games").param("status", "PLAYED,PLAYING").param("minRating", "4"), user))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        // Orden por nombre
        JsonNode sorted = read(mvc.perform(auth(get("/api/games").param("sort", "name"), user)).andReturn());
        assertThat(sorted.get("content").get(0).get("name").asText()).isEqualTo("Aventura Alta");
        // Comodines del usuario no rompen la búsqueda
        mvc.perform(auth(get("/api/games").param("search", "%_"), user))
                .andExpect(jsonPath("$.page.totalElements").value(0));
        // Estado no válido -> 400 claro
        mvc.perform(auth(get("/api/games").param("status", "NOPE"), user)).andExpect(status().isBadRequest());

        mvc.perform(auth(get("/api/games/filters"), user))
                .andExpect(jsonPath("$.platforms.length()").value(2));

        // Rankings: añadir, reordenar y borrar el juego (cascada)
        long r1 = read(mvc.perform(auth(jsonBody(post("/api/rankings"), Map.of("listName", "Top", "gameId", zelda)), user))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        mvc.perform(auth(jsonBody(post("/api/rankings"), Map.of("listName", "Top", "gameId", racing, "position", 1)), user))
                .andExpect(status().isCreated());
        mvc.perform(auth(patch("/api/rankings/" + r1 + "/reorder").param("position", "1"), user))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gameId").value(zelda))
                .andExpect(jsonPath("$[1].position").value(2));

        mvc.perform(auth(delete("/api/games/" + zelda), user)).andExpect(status().isNoContent());
        mvc.perform(auth(get("/api/rankings").param("listName", "Top"), user))
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void searchReportsUnavailableWhenRawgIsNotConfigured() throws Exception {
        TestUser user = registerUser();
        mvc.perform(auth(get("/api/catalog/search").param("q", "zelda"), user))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").exists());
        mvc.perform(auth(get("/api/catalog/status"), user))
                .andExpect(jsonPath("$.searchAvailable").value(false));
    }
}
