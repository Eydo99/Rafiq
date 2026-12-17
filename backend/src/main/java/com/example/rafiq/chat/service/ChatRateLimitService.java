package com.example.rafiq.chat.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.TimeMeter;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChatRateLimitService {

    private final Cache<UUID, Bucket> buckets =
            Caffeine.newBuilder()
                    .expireAfterAccess(Duration.ofMinutes(10))
                    .maximumSize(10_000)
                    .build();

    private final TimeMeter timeMeter;

    public ChatRateLimitService() {
        this(TimeMeter.SYSTEM_MILLISECONDS);
    }

    ChatRateLimitService(TimeMeter timeMeter) {
        this.timeMeter = timeMeter;
    }

    public void checkRateLimit(UUID userId) {
        Bucket bucket = buckets.get(userId, id -> createBucket());
        if (!bucket.tryConsume(1)) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Rate limit exceeded. Please wait before sending more messages.");
        }
    }

    private Bucket createBucket() {
        Bandwidth limit =
                Bandwidth.builder()
                        .capacity(5)
                        .refillIntervally(5, Duration.ofSeconds(10))
                        .build();
        return Bucket.builder()
                .addLimit(limit)
                .withCustomTimePrecision(timeMeter)
                .build();
    }
}
