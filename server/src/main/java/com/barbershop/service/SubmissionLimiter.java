package com.barbershop.service;

import java.time.Clock;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.barbershop.error.ApiException;
import com.barbershop.error.ErrorCode;
import com.barbershop.util.SlidingWindowCounter;

/**
 * Spam protection for the public forms: one IP address may post at most
 * app.limits.reviews-per-hour reviews and app.limits.messages-per-hour contact messages per hour.
 */
@Component
public class SubmissionLimiter {

    private static final Duration WINDOW = Duration.ofHours(1);

    private final SlidingWindowCounter reviews;
    private final SlidingWindowCounter messages;
    private final int maxReviews;
    private final int maxMessages;

    public SubmissionLimiter(Clock clock,
            @Value("${app.limits.reviews-per-hour}") int maxReviews,
            @Value("${app.limits.messages-per-hour}") int maxMessages) {
        this.reviews = new SlidingWindowCounter(WINDOW, clock);
        this.messages = new SlidingWindowCounter(WINDOW, clock);
        this.maxReviews = maxReviews;
        this.maxMessages = maxMessages;
    }

    /** @throws ApiException 429 when this IP already sent too many reviews this hour */
    public void checkReview(String ip) {
        if (!reviews.tryRecord(ip, maxReviews)) {
            throw tooMany("reviews");
        }
    }

    /** @throws ApiException 429 when this IP already sent too many messages this hour */
    public void checkMessage(String ip) {
        if (!messages.tryRecord(ip, maxMessages)) {
            throw tooMany("messages");
        }
    }

    @Scheduled(fixedRate = 15 * 60 * 1000)
    public void purgeExpired() {
        reviews.purgeExpired();
        messages.purgeExpired();
    }

    private static ApiException tooMany(String what) {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.TOO_MANY_SUBMISSIONS,
                "You've sent several " + what + " already. Please try again in an hour.");
    }
}
