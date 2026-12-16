package com.listajuegos.security;

import com.listajuegos.config.AppProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/** Cookie HttpOnly con el JWT: no accesible desde JavaScript (mitiga robo de sesión por XSS). */
@Component
public class AuthCookieService {

    private final AppProperties.Auth auth;

    public AuthCookieService(AppProperties props) {
        this.auth = props.auth();
    }

    public ResponseCookie create(String token, Duration maxAge) {
        return base(token).maxAge(maxAge).build();
    }

    public ResponseCookie clear() {
        return base("").maxAge(0).build();
    }

    public Optional<String> read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return Optional.empty();
        }
        for (Cookie cookie : cookies) {
            if (auth.cookieName().equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                return Optional.of(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(auth.cookieName(), value)
                .httpOnly(true)
                .secure(auth.cookieSecure())
                .sameSite("Strict")
                .path("/api");
    }
}
