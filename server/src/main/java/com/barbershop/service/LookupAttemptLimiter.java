package com.barbershop.service;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.barbershop.config.BookingRules;

/**
 * Stops anyone from guessing booking codes: after 5 failed code + phone attempts
 * from one IP address within 15 minutes, further attempts are refused until the
 * oldest failure is older than 15 minutes. Kept in memory, which is enough for one server.
 *
 * A successful lookup deliberately does NOT clear the failures: otherwise someone could
 * alternate guesses with lookups of their own booking and never be blocked.
 */
@Component
public class LookupAttemptLimiter {

    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();
    private final BookingRules rules;
    private final Clock clock;

    public LookupAttemptLimiter(BookingRules rules, Clock clock) {
        this.rules = rules;
        this.clock = clock;
    }

    public boolean isBlocked(String key) {
        Deque<Instant> recent = failures.get(key);
        if (recent == null) {
            return false;
        }
        synchronized (recent) {
            dropExpired(recent);
            return recent.size() >= rules.maxFailedLookups();
        }
    }

    public void recordFailure(String key) {
        Deque<Instant> recent = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (recent) {
            dropExpired(recent);
            recent.addLast(clock.instant());
        }
    }

    /** Forgets IPs whose failures have all expired, so memory does not keep growing. */
    @Scheduled(fixedRateString = "${app.booking.lookup-window}")
    public void purgeExpired() {
        failures.entrySet().removeIf(entry -> {
            Deque<Instant> recent = entry.getValue();
            synchronized (recent) {
                dropExpired(recent);
                return recent.isEmpty();
            }
        });
    }

    boolean isTracking(String key) {
        return failures.containsKey(key);
    }

    private void dropExpired(Deque<Instant> recent) {
        Instant cutoff = clock.instant().minus(rules.lookupWindow());
        while (!recent.isEmpty() && recent.peekFirst().isBefore(cutoff)) {
            recent.removeFirst();
        }
    }
}
