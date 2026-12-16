package com.listajuegos.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String RAWG_SEARCH = "rawgSearch";
    public static final String RAWG_DETAILS = "rawgDetails";
    public static final String RAWG_STORES = "rawgStores";

    @Bean
    public CacheManager cacheManager() {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
                build(RAWG_SEARCH, Duration.ofHours(6), 2_000),
                build(RAWG_DETAILS, Duration.ofHours(24), 2_000),
                build(RAWG_STORES, Duration.ofHours(24), 2_000)
        ));
        return manager;
    }

    private CaffeineCache build(String name, Duration ttl, long maxSize) {
        return new CaffeineCache(name, Caffeine.newBuilder()
                .expireAfterWrite(ttl)
                .maximumSize(maxSize)
                .build());
    }
}
