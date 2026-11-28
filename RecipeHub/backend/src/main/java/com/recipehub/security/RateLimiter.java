package com.recipehub.security;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory fixed-window rate limiter keyed by (bucket, client). Suitable for a single backend
 * instance; a multi-instance deployment should move this to Redis or the reverse proxy
 * (documented in docs/SECURITY.md).
 */
@Component
public class RateLimiter {
    private static final long WINDOW_MS = 60_000;

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /** @return 0 if allowed, otherwise the number of seconds until the window resets. */
    public long tryAcquire(String key, int limitPerMinute) {
        long now = clock.millis();
        Window w = windows.compute(key, (k, existing) -> {
            if (existing == null || now - existing.start >= WINDOW_MS) {
                return new Window(now, 1);
            }
            return new Window(existing.start, existing.count + 1);
        });
        if (w.count <= limitPerMinute) {
            return 0;
        }
        return Math.max(1, (w.start + WINDOW_MS - now + 999) / 1000);
    }

    @Scheduled(fixedDelay = 300_000)
    void evictExpired() {
        long now = clock.millis();
        windows.entrySet().removeIf(e -> now - e.getValue().start >= WINDOW_MS);
    }

    public void reset() {
        windows.clear();
    }

    private record Window(long start, int count) {}
}
