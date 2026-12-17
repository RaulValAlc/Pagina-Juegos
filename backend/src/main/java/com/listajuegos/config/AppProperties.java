package com.listajuegos.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;

/**
 * Configuración tipada de la aplicación (prefijo {@code app.*} en application.yml).
 */
@ConfigurationProperties(prefix = "app")
public record AppProperties(Jwt jwt, Auth auth, Cors cors, Rawg rawg, Prices prices) {

    public record Jwt(String secret,
                      @DefaultValue("86400000") long expirationMs,
                      @DefaultValue("false") boolean allowEphemeralSecret) {
    }

    public record Auth(@DefaultValue("lj_session") String cookieName,
                       @DefaultValue("true") boolean cookieSecure,
                       @DefaultValue("8") int maxLoginAttempts,
                       @DefaultValue("15") int loginLockMinutes,
                       @DefaultValue("10") int maxRegistrationsPerHour,
                       String netlifyProxySecret,
                       @DefaultValue("true") boolean trustRealIpHeader) {
    }

    public record Cors(@DefaultValue("http://localhost:5173") List<String> allowedOrigins) {
    }

    public record Rawg(String key, @DefaultValue("https://api.rawg.io/api") String baseUrl) {
        public boolean configured() {
            return key != null && !key.isBlank() && !key.startsWith("your-");
        }
    }

    public record Prices(@DefaultValue("ES") String country,
                         @DefaultValue("EUR") String currency,
                         @DefaultValue("360") long staleAfterMinutes,
                         @DefaultValue("5") long manualRefreshCooldownMinutes,
                         @DefaultValue("true") boolean schedulerEnabled,
                         @DefaultValue("0 15 */6 * * *") String refreshCron,
                         @DefaultValue("60") int refreshBatchSize,
                         @DefaultValue Steam steam,
                         @DefaultValue Itad itad,
                         @DefaultValue Ggdeals ggdeals) {
    }

    public record Steam(@DefaultValue("true") boolean enabled) {
    }

    public record Itad(String key) {
        public boolean configured() {
            return key != null && !key.isBlank();
        }
    }

    public record Ggdeals(String key, @DefaultValue("es") String region) {
        public boolean configured() {
            return key != null && !key.isBlank();
        }
    }
}
