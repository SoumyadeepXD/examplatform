package com.clgexam.server.service;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

@Service
public class RateLimiterService {

    private final ConcurrentHashMap<String, Bucket> submissionBuckets = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Bucket> violationBuckets = new ConcurrentHashMap<>();

    // 1 submission every 5 seconds
    private final Bandwidth submissionLimit = Bandwidth.builder()
            .capacity(1)
            .refillIntervally(1, Duration.ofSeconds(5))
            .build();

    // 1 violation every 1 second
    private final Bandwidth violationLimit = Bandwidth.builder()
            .capacity(1)
            .refillIntervally(1, Duration.ofSeconds(1))
            .build();

    public boolean tryConsumeSubmission(Long studentId) {
        Bucket bucket = submissionBuckets.computeIfAbsent(String.valueOf(studentId), k -> 
                Bucket.builder().addLimit(submissionLimit).build());
        return bucket.tryConsume(1);
    }

    public boolean tryConsumeViolation(String sessionId) {
        Bucket bucket = violationBuckets.computeIfAbsent(sessionId, k -> 
                Bucket.builder().addLimit(violationLimit).build());
        return bucket.tryConsume(1);
    }
}
