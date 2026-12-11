package com.voting.system.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.voting.system.config.SecurityProperties;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Service;

/**
 * In-memory sliding-window rate limiter backed by Caffeine.
 * Note: For horizontally scaled multi-node production clusters, replace with Redis-backed limits.
 */
@Service
public class RateLimitService {

    private final SecurityProperties properties;
    private final Cache<String, AtomicInteger> apiCounters;
    private final Cache<String, AtomicInteger> loginCounters;

    public RateLimitService(SecurityProperties properties) {
        this.properties = properties;
        this.apiCounters = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(1))
            .maximumSize(50_000)
            .build();
        this.loginCounters = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofSeconds(properties.getRateLimit().getLoginWindowSeconds()))
            .maximumSize(50_000)
            .build();
    }

    public boolean allowApiRequest(String clientIp) {
        AtomicInteger count = apiCounters.get(clientIp, k -> new AtomicInteger(0));
        return count != null && count.incrementAndGet() <= properties.getRateLimit().getApiRequestsPerMinute();
    }

    public boolean allowLoginAttempt(String key) {
        AtomicInteger count = loginCounters.get(key, k -> new AtomicInteger(0));
        return count != null && count.incrementAndGet() <= properties.getRateLimit().getLoginMaxAttempts() * 2;
    }
}
