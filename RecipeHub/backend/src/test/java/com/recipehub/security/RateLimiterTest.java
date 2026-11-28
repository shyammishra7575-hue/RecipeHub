package com.recipehub.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimiterTest {
    private final AtomicLong now = new AtomicLong(1_000_000);
    private final Clock clock = new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now.get()); }
        @Override public long millis() { return now.get(); }
    };

    @Test
    void allowsUpToLimitThenBlocksUntilWindowResets() {
        RateLimiter limiter = new RateLimiter(clock);
        for (int i = 0; i < 3; i++) assertThat(limiter.tryAcquire("auth:1.2.3.4", 3)).isZero();
        long retry = limiter.tryAcquire("auth:1.2.3.4", 3);
        assertThat(retry).isBetween(1L, 60L);
        assertThat(limiter.tryAcquire("auth:5.6.7.8", 3)).as("other clients unaffected").isZero();
        now.addAndGet(60_000);
        assertThat(limiter.tryAcquire("auth:1.2.3.4", 3)).isZero();
    }
}
