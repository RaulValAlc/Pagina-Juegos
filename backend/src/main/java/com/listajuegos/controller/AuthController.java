package com.listajuegos.controller;

import com.listajuegos.config.AppProperties;
import com.listajuegos.dto.AuthResponse;
import com.listajuegos.dto.LoginRequest;
import com.listajuegos.dto.RegisterRequest;
import com.listajuegos.dto.UserResponse;
import com.listajuegos.security.AuthCookieService;
import com.listajuegos.security.AuthenticatedUser;
import com.listajuegos.security.ClientIpResolver;
import com.listajuegos.security.JwtTokenProvider;
import com.listajuegos.security.RequestRateLimiter;
import com.listajuegos.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación")
public class AuthController {

    private final AuthService authService;
    private final AuthCookieService cookieService;
    private final JwtTokenProvider jwtTokenProvider;
    private final RequestRateLimiter rateLimiter;
    private final AppProperties appProperties;
    private final ClientIpResolver clientIpResolver;

    @PostMapping("/register")
    @Operation(summary = "Crear una cuenta e iniciar sesión")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest http) {
        rateLimiter.checkPerHour("register:" + clientIpResolver.resolve(http), maxRegistrationsPerHour());
        return withCookie(HttpStatus.CREATED, authService.register(request));
    }

    private int maxRegistrationsPerHour() {
        return appProperties.auth().maxRegistrationsPerHour();
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión con usuario o email")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return withCookie(HttpStatus.OK, authService.login(request, clientIpResolver.resolve(http)));
    }

    @PostMapping("/logout")
    @Operation(summary = "Cerrar sesión (borra la cookie)")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, cookieService.clear().toString())
                .build();
    }

    @GetMapping("/me")
    @Operation(summary = "Usuario de la sesión actual (para restaurar la sesión al recargar)")
    public UserResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
        return authService.me(user.id());
    }

    private ResponseEntity<AuthResponse> withCookie(HttpStatus status, AuthResponse response) {
        return ResponseEntity.status(status)
                .header(HttpHeaders.SET_COOKIE,
                        cookieService.create(response.token(), jwtTokenProvider.getExpiration()).toString())
                .body(response);
    }
}
