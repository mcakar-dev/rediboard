package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.CliRateLimitException;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CliExecutionLimiterTest {

    private static final String INSTANCE_ID = "local-redis";

    @Test
    void givenMaxConcurrentPermitsAcquired_whenNextAcquireCalled_thenThrowsCliRateLimitExceptionUntilReleased() {
        Clock clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneOffset.UTC);
        CliExecutionLimiter limiter = new CliExecutionLimiter(2, 10, Duration.ofSeconds(10), clock);

        limiter.acquire(INSTANCE_ID);
        limiter.acquire(INSTANCE_ID);

        Assertions.assertThatThrownBy(() -> limiter.acquire(INSTANCE_ID))
                .isInstanceOf(CliRateLimitException.class)
                .satisfies(ex -> {
                    CliRateLimitException rateEx = (CliRateLimitException) ex;
                    Assertions.assertThat(rateEx.getErrorCode()).isEqualTo(ErrorCode.RATE_LIMITED);
                    Assertions.assertThat(rateEx.getHttpStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                });

        limiter.release(INSTANCE_ID);
        limiter.acquire(INSTANCE_ID);
        limiter.release(INSTANCE_ID);
        limiter.release(INSTANCE_ID);
        limiter.release("unknown-instance");
    }

    @Test
    void givenRateWindowExhausted_whenWindowAdvances_thenAcceptsNewCommands() {
        AtomicReference<Instant> currentInstant =
                new AtomicReference<>(Instant.parse("2026-11-15T10:00:00Z"));
        Clock mutableClock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return currentInstant.get();
            }
        };
        CliExecutionLimiter limiter =
                new CliExecutionLimiter(5, 2, Duration.ofSeconds(10), mutableClock);

        limiter.acquire(INSTANCE_ID);
        limiter.release(INSTANCE_ID);
        currentInstant.set(Instant.parse("2026-11-15T10:00:05Z"));
        limiter.acquire(INSTANCE_ID);
        limiter.release(INSTANCE_ID);

        Assertions.assertThatThrownBy(() -> limiter.acquire(INSTANCE_ID))
                .isInstanceOf(CliRateLimitException.class)
                .hasMessageContaining("rate limit exceeded");

        currentInstant.set(Instant.parse("2026-11-15T10:00:10Z"));
        limiter.acquire(INSTANCE_ID);
        limiter.release(INSTANCE_ID);
    }

    @Test
    void givenConfiguredSafetyProperties_whenAcquireAndRelease_thenUsesConfiguredLimits() {
        CliSafetyProperties customProperties = new CliSafetyProperties(
                CliSafetyProperties.DEFAULT_ENABLED, false, Set.of(), 1, 5, Duration.ofSeconds(15));
        CliExecutionLimiter configuredLimiter = new CliExecutionLimiter(customProperties);

        configuredLimiter.acquire(INSTANCE_ID);
        Assertions.assertThatThrownBy(() -> configuredLimiter.acquire(INSTANCE_ID))
                .isInstanceOf(CliRateLimitException.class)
                .hasMessageContaining("limit 1");
        configuredLimiter.release(INSTANCE_ID);
    }
}
