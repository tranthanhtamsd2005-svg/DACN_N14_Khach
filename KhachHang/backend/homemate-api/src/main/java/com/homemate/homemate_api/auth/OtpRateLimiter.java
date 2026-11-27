package com.homemate.homemate_api.auth;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

// Secondary per-IP guard for a single development instance. The database enforces per-phone limits.
@Component
public class OtpRateLimiter {
    private final ConcurrentHashMap<String, Deque<Instant>> attempts = new ConcurrentHashMap<>();

    public void check(String ip, Instant now) {
        if (attempts.size() > 10_000) {
            for (String key : attempts.keySet()) {
                attempts.computeIfPresent(key, (ignored, history) -> {
                    while (!history.isEmpty() && history.peekFirst().isBefore(now.minusSeconds(3600))) history.removeFirst();
                    return history.isEmpty() ? null : history;
                });
            }
        }
        if (attempts.size() > 10_000) throw new AuthInputException(HttpStatus.TOO_MANY_REQUESTS, "Thử lại sau");
        attempts.compute(ip, (ignored, previous) -> {
            Deque<Instant> history = previous == null ? new ArrayDeque<>() : previous;
            while (!history.isEmpty() && history.peekFirst().isBefore(now.minusSeconds(3600))) history.removeFirst();
            if (history.size() >= 20) throw new AuthInputException(HttpStatus.TOO_MANY_REQUESTS, "Thử lại sau");
            history.addLast(now);
            return history;
        });
    }
}
