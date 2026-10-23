package io.github.mcakardev.rediboard.service.impl;

import io.github.mcakardev.rediboard.client.ReactiveRedisKeyClient;
import io.github.mcakardev.rediboard.exception.ConnectionException;
import io.github.mcakardev.rediboard.exception.RediBoardException;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.service.InstanceService;
import io.github.mcakardev.rediboard.service.KeyService;
import java.time.Duration;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
public class KeyServiceImpl implements KeyService {

    private static final String QUERY_NULL_MESSAGE = "query must not be null";
    private static final Duration SCAN_TIMEOUT = Duration.ofSeconds(5);

    private final InstanceService instanceService;
    private final ReactiveRedisKeyClient keyClient;

    @Override
    public Mono<KeyScanPage> scanKeys(String instanceId, int database, KeyScanQuery query) {
        Objects.requireNonNull(query, QUERY_NULL_MESSAGE);
        return Mono.defer(() -> {
            ConnectionTarget target = instanceService.resolveTarget(instanceId, database);
            return keyClient
                    .scanKeys(target, query)
                    .timeout(SCAN_TIMEOUT)
                    .onErrorMap(ex -> ex instanceof RediBoardException
                            ? ex
                            : new ConnectionException(instanceId, resolveErrorMessage(ex), ex));
        });
    }

    private static String resolveErrorMessage(Throwable ex) {
        return StringUtils.isBlank(ex.getMessage()) ? ex.getClass().getSimpleName() : ex.getMessage();
    }
}
