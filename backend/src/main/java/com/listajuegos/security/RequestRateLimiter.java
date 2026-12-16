package com.listajuegos.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.listajuegos.exception.TooManyRequestsException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Limitador de ventana fija en memoria para operaciones costosas por usuario
 * (búsquedas en RAWG, registro, refrescos de precios...).
 */
@Component
public class RequestRateLimiter {

    private final Cache<String, AtomicInteger> perMinute = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(1))
            .maximumSize(200_000)
            .build();

    private final Cache<String, AtomicInteger> perHour = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofHours(1))
            .maximumSize(200_000)
            .build();

    public void checkPerMinute(String key, int limit) {
        if (perMinute.get(key, k -> new AtomicInteger()).incrementAndGet() > limit) {
            throw new TooManyRequestsException("Demasiadas peticiones. Espera un momento.", 60);
        }
    }

    public void checkPerHour(String key, int limit) {
        if (perHour.get(key, k -> new AtomicInteger()).incrementAndGet() > limit) {
            throw new TooManyRequestsException("Has alcanzado el límite de peticiones. Inténtalo más tarde.", 3600);
        }
    }
}
