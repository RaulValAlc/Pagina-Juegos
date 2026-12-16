package com.listajuegos.service.pricing.provider;

import java.time.Duration;

/**
 * Control de ritmo por proveedor: garantiza un intervalo mínimo entre peticiones y
 * respeta el Retry-After cuando la API responde 429. Si la espera necesaria supera
 * {@code maxWait}, la petición se descarta en lugar de bloquear el hilo.
 */
public class ProviderThrottle {

    private final long minIntervalMs;
    private long nextAllowedAt = 0L;
    private long cooldownUntil = 0L;

    public ProviderThrottle(Duration minInterval) {
        this.minIntervalMs = minInterval.toMillis();
    }

    public boolean acquire(Duration maxWait) {
        long waitMs;
        synchronized (this) {
            long now = System.currentTimeMillis();
            if (cooldownUntil > now) {
                return false;
            }
            long slot = Math.max(now, nextAllowedAt);
            waitMs = slot - now;
            if (waitMs > maxWait.toMillis()) {
                return false;
            }
            nextAllowedAt = slot + minIntervalMs;
        }
        if (waitMs > 0) {
            try {
                Thread.sleep(waitMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }
        }
        return true;
    }

    public synchronized void cooldown(Duration duration) {
        cooldownUntil = Math.max(cooldownUntil, System.currentTimeMillis() + duration.toMillis());
    }

    public synchronized boolean isCoolingDown() {
        return cooldownUntil > System.currentTimeMillis();
    }

    /** Interpreta la cabecera Retry-After (segundos); por defecto 60 s. */
    public static Duration retryAfter(String header) {
        try {
            return Duration.ofSeconds(Math.min(3600, Math.max(1, Long.parseLong(header.trim()))));
        } catch (Exception e) {
            return Duration.ofSeconds(60);
        }
    }
}
