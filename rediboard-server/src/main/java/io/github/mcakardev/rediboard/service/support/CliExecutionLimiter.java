package io.github.mcakardev.rediboard.service.support;

import io.github.mcakardev.rediboard.config.CliSafetyProperties;
import io.github.mcakardev.rediboard.exception.CliRateLimitException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class CliExecutionLimiter {

    private static final String CONCURRENCY_LIMIT_TEMPLATE =
            "Too many concurrent CLI commands running for instance '%s' (limit %d). Try again shortly.";
    private static final String RATE_LIMIT_TEMPLATE =
            "CLI command rate limit exceeded for instance '%s' (max %d commands per %ds).";

    private final int maxConcurrentPerInstance;
    private final int maxRequestsPerWindow;
    private final Duration rateWindow;
    private final Clock clock;
    private final ConcurrentMap<String, InstanceQuota> quotas = new ConcurrentHashMap<>();

    @Autowired
    public CliExecutionLimiter(CliSafetyProperties safetyProperties) {
        this(
                safetyProperties.maxConcurrent(),
                safetyProperties.maxRequestsPerWindow(),
                safetyProperties.rateWindow(),
                Clock.systemUTC());
    }

    CliExecutionLimiter(
            int maxConcurrentPerInstance,
            int maxRequestsPerWindow,
            Duration rateWindow,
            Clock clock) {
        this.maxConcurrentPerInstance = maxConcurrentPerInstance;
        this.maxRequestsPerWindow = maxRequestsPerWindow;
        this.rateWindow = rateWindow;
        this.clock = clock;
    }

    public void acquire(String instanceId) {
        InstanceQuota quota = quotas.computeIfAbsent(
                instanceId, key -> new InstanceQuota(maxConcurrentPerInstance));
        if (!quota.concurrentPermits.tryAcquire()) {
            throw new CliRateLimitException(
                    CONCURRENCY_LIMIT_TEMPLATE.formatted(instanceId, maxConcurrentPerInstance));
        }
        if (!quota.tryRecordRequest(Instant.now(clock), rateWindow, maxRequestsPerWindow)) {
            quota.concurrentPermits.release();
            throw new CliRateLimitException(
                    RATE_LIMIT_TEMPLATE.formatted(
                            instanceId, maxRequestsPerWindow, rateWindow.toSeconds()));
        }
    }

    public void release(String instanceId) {
        InstanceQuota quota = quotas.get(instanceId);
        if (quota != null) {
            quota.concurrentPermits.release();
        }
    }

    private static final class InstanceQuota {

        private final Semaphore concurrentPermits;
        private final Deque<Instant> requestTimestamps = new ArrayDeque<>();

        private InstanceQuota(int maxConcurrent) {
            this.concurrentPermits = new Semaphore(maxConcurrent);
        }

        private synchronized boolean tryRecordRequest(
                Instant now, Duration window, int maxRequests) {
            Instant cutoff = now.minus(window);
            while (!requestTimestamps.isEmpty() && !requestTimestamps.peekFirst().isAfter(cutoff)) {
                requestTimestamps.pollFirst();
            }
            if (requestTimestamps.size() >= maxRequests) {
                return false;
            }
            requestTimestamps.addLast(now);
            return true;
        }
    }
}
