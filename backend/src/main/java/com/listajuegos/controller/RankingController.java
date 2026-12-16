package com.listajuegos.controller;

import com.listajuegos.dto.RankingRequest;
import com.listajuegos.dto.RankingResponse;
import com.listajuegos.security.AuthenticatedUser;
import com.listajuegos.service.RankingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/rankings")
@RequiredArgsConstructor
@Tag(name = "Rankings")
public class RankingController {

    private final RankingService rankingService;

    @GetMapping
    public List<RankingResponse> list(@RequestParam(required = false) String listName,
                                      @AuthenticationPrincipal AuthenticatedUser user) {
        return rankingService.list(user.id(), listName);
    }

    @GetMapping("/lists")
    public List<String> listNames(@AuthenticationPrincipal AuthenticatedUser user) {
        return rankingService.listNames(user.id());
    }

    @PostMapping
    public ResponseEntity<RankingResponse> add(@Valid @RequestBody RankingRequest request,
                                               @AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(rankingService.add(request, user.id()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remove(@PathVariable Long id, @AuthenticationPrincipal AuthenticatedUser user) {
        rankingService.remove(id, user.id());
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/reorder")
    public List<RankingResponse> reorder(@PathVariable Long id, @RequestParam int position,
                                         @AuthenticationPrincipal AuthenticatedUser user) {
        return rankingService.reorder(id, position, user.id());
    }
}
