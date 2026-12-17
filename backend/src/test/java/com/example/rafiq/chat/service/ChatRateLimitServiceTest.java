package com.example.rafiq.chat.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.bucket4j.TimeMeter;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ChatRateLimitServiceTest {

    private static final UUID USER_A = UUID.randomUUID();
    private static final UUID USER_B = UUID.randomUUID();

    private FakeTimeMeter timeMeter;
    private ChatRateLimitService service;

    @BeforeEach
    void setUp() {
        timeMeter = new FakeTimeMeter();
        service = new ChatRateLimitService(timeMeter);
    }

    @Test
    void allowsFirst5ConsecutiveCalls() {
        for (int i = 0; i < 5; i++) {
            assertThatCode(() -> service.checkRateLimit(USER_A)).doesNotThrowAnyException();
        }
    }

    @Test
    void throwsTooManyRequestsOn6thCallWithin10Seconds() {
        for (int i = 0; i < 5; i++) {
            service.checkRateLimit(USER_A);
        }

        assertThatThrownBy(() -> service.checkRateLimit(USER_A))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                .isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void rateLimitingUserADoesNotBlockUserB() {
        for (int i = 0; i < 5; i++) {
            service.checkRateLimit(USER_A);
        }
        assertThatThrownBy(() -> service.checkRateLimit(USER_A))
                .isInstanceOf(ResponseStatusException.class);

        assertThatCode(() -> service.checkRateLimit(USER_B)).doesNotThrowAnyException();
    }

    @Test
    void allowsSendingAgainAfterAdvancingTimeBy10Seconds() {
        for (int i = 0; i < 5; i++) {
            service.checkRateLimit(USER_A);
        }
        assertThatThrownBy(() -> service.checkRateLimit(USER_A))
                .isInstanceOf(ResponseStatusException.class);

        timeMeter.advanceSeconds(10);

        assertThatCode(() -> service.checkRateLimit(USER_A)).doesNotThrowAnyException();
    }

    private static final class FakeTimeMeter implements TimeMeter {
        private long nanos = 1_000_000_000L;

        @Override
        public long currentTimeNanos() {
            return nanos;
        }

        @Override
        public boolean isWallClockBased() {
            return false;
        }

        void advanceSeconds(long seconds) {
            nanos += TimeUnit.SECONDS.toNanos(seconds);
        }
    }
}
