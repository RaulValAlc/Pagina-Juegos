package com.listajuegos.controller;

import com.listajuegos.dto.AddWishlistRequest;
import com.listajuegos.dto.GameResponse;
import com.listajuegos.dto.UpdateWishlistRequest;
import com.listajuegos.dto.WishlistItemResponse;
import com.listajuegos.security.AuthenticatedUser;
import com.listajuegos.service.WishlistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/wishlist")
@RequiredArgsConstructor
@Tag(name = "Wishlist")
public class WishlistController {

    private final WishlistService wishlistService;

    @GetMapping
    @Operation(summary = "Wishlist con mejor precio, mínimo registrado e indicador de oferta",
            description = "sort: added, price, discount, proximity, name")
    public List<WishlistItemResponse> list(@RequestParam(defaultValue = "added") String sort,
                                           @AuthenticationPrincipal AuthenticatedUser user) {
        return wishlistService.list(user.id(), sort);
    }

    @PostMapping
    public ResponseEntity<WishlistItemResponse> add(@Valid @RequestBody AddWishlistRequest request,
                                                    @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(wishlistService.add(request, user.id()));
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Cambiar plataforma o precio objetivo")
    public WishlistItemResponse update(@PathVariable Long id, @Valid @RequestBody UpdateWishlistRequest request,
                                       @AuthenticationPrincipal AuthenticatedUser user) {
        return wishlistService.update(id, request, user.id());
    }

    @PostMapping("/{id}/purchase")
    @Operation(summary = "Marcar como comprado: pasa a la biblioteca y sale de la wishlist")
    public GameResponse purchase(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        return wishlistService.purchase(id, user.id());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remove(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        wishlistService.remove(id, user.id());
        return ResponseEntity.noContent().build();
    }
}
