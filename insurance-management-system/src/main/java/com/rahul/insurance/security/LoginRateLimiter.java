package com.rahul.insurance.security;

import com.rahul.insurance.config.AppProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Limits login and register attempts per IP address (fixed one-minute window).
 * This slows down password-guessing (brute force) and credential-stuffing attacks.
 *
 * In-memory is fine for a single server. With several servers, move this to Redis.
 */
@Component
public class LoginRateLimiter {

    private final int maxPerMinute;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();

    public LoginRateLimiter(AppProperties props) {
        this.maxPerMinute = props.security().loginAttemptsPerMinute();
    }

    /** Returns true if this attempt is allowed. */
    public boolean tryAcquire(String key) {
        long minute = System.currentTimeMillis() / 60_000;
        Window w = windows.compute(key, (k, old) ->
            (old == null || old.minute != minute) ? new Window(minute) : old);
        return w.count.incrementAndGet() <= maxPerMinute;
    }

    /** Drop old windows so the map does not grow forever. */
    @Scheduled(fixedRate = 300_000)
    public void cleanUp() {
        long minute = System.currentTimeMillis() / 60_000;
        windows.entrySet().removeIf(e -> e.getValue().minute < minute);
    }

    private static final class Window {
        final long minute;
        final AtomicInteger count = new AtomicInteger();

        Window(long minute) {
            this.minute = minute;
        }
    }
}
