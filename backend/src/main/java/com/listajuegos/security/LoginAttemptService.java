package com.listajuegos.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.listajuegos.config.AppProperties;
import com.listajuegos.exception.TooManyRequestsException;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Protección contra fuerza bruta: tras N intentos fallidos para el mismo usuario
 * o desde la misma IP, se bloquean los intentos durante unos minutos.
 */
@Service
public class LoginAttemptService {

    private final int maxAttempts;
    private final int maxAttemptsPerIp;
    private final long lockSeconds;
    private final Cache<String, AtomicInteger> failures;

    public LoginAttemptService(AppProperties props) {
        this.maxAttempts = props.auth().maxLoginAttempts();
        this.maxAttemptsPerIp = maxAttempts * 4;
        this.lockSeconds = Duration.ofMinutes(props.auth().loginLockMinutes()).toSeconds();
        this.failures = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofMinutes(props.auth().loginLockMinutes()))
                .maximumSize(100_000)
                .build();
    }

    public void checkAllowed(String login, String ip) {
        if (count(userKey(login)) >= maxAttempts || count(ipKey(ip)) >= maxAttemptsPerIp) {
            throw new TooManyRequestsException(
                    "Demasiados intentos fallidos. Espera unos minutos antes de volver a intentarlo.", lockSeconds);
        }
    }

    public void recordFailure(String login, String ip) {
        failures.get(userKey(login), k -> new AtomicInteger()).incrementAndGet();
        failures.get(ipKey(ip), k -> new AtomicInteger()).incrementAndGet();
    }

    public void recordSuccess(String login) {
        failures.invalidate(userKey(login));
    }

    private int count(String key) {
        AtomicInteger value = failures.getIfPresent(key);
        return value == null ? 0 : value.get();
    }

    private static String userKey(String login) {
        return "u:" + (login == null ? "" : login.trim().toLowerCase(Locale.ROOT));
    }

    private static String ipKey(String ip) {
        return "ip:" + ip;
    }
}
