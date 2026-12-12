package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.ListElementRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementSetCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementsPushCommand;
import io.github.mcakardev.rediboard.model.domain.RedisListKeyDetail;
import io.github.mcakardev.rediboard.model.enums.ListPushPosition;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisListClient implements ReactiveRedisListClient {

    private static final long DEFAULT_METRIC_ZERO = RedisKeyMetadataHelper.DEFAULT_METRIC_ZERO;
    private static final long SINGLE_AFFECTED_COUNT = 1L;
    private static final String INDEX_OUT_OF_RANGE_MARKER = "index out of range";
    private static final String INDEX_OUT_OF_RANGE_TEMPLATE =
            "List index %d is out of range for key '%s'";

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<RedisListKeyDetail> getListKey(ConnectionTarget target, KeyDetailQuery query) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> fetchListKeyDetail(commands, query));
    }

    @Override
    public Mono<CollectionMutationResult> pushElements(
            ConnectionTarget target, ListElementsPushCommand command) {
        String[] valueArray = command.values().toArray(String[]::new);
        long pushedCount = valueArray.length;
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.LIST)
                        .then(Mono.defer(() -> executePush(commands, command.key(), command.position(), valueArray)))
                        .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                        .map(ignored -> new CollectionMutationResult(command.key(), pushedCount)));
    }

    @Override
    public Mono<CollectionMutationResult> setElementAtIndex(
            ConnectionTarget target, ListElementSetCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.LIST)
                        .then(Mono.defer(() -> commands.lset(command.key(), command.index(), command.value())))
                        .onErrorMap(
                                LettuceReactiveRedisListClient::isIndexOutOfRangeError,
                                ex -> new IllegalArgumentException(
                                        INDEX_OUT_OF_RANGE_TEMPLATE.formatted(command.index(), command.key()), ex))
                        .defaultIfEmpty(StringUtils.EMPTY)
                        .map(ignored -> new CollectionMutationResult(command.key(), SINGLE_AFFECTED_COUNT)));
    }

    @Override
    public Mono<CollectionMutationResult> removeElements(
            ConnectionTarget target, ListElementRemoveCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.LIST)
                        .then(Mono.defer(() -> commands.lrem(command.key(), command.count(), command.value())))
                        .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                        .map(removedCount -> new CollectionMutationResult(command.key(), removedCount)));
    }

    private static boolean isIndexOutOfRangeError(Throwable ex) {
        if (!(ex instanceof RedisCommandExecutionException) || ex.getMessage() == null) {
            return false;
        }
        return ex.getMessage().toLowerCase(Locale.ROOT).contains(INDEX_OUT_OF_RANGE_MARKER);
    }

    private static Mono<Long> executePush(
            RedisReactiveCommands<String, String> commands,
            String key,
            ListPushPosition position,
            String[] values) {
        if (position == ListPushPosition.HEAD) {
            return commands.lpush(key, values);
        }
        return commands.rpush(key, values);
    }

    private static Mono<RedisListKeyDetail> fetchListKeyDetail(
            RedisReactiveCommands<String, String> commands, KeyDetailQuery query) {
        String key = query.key();
        long start = query.offset();
        long stop = start + query.limit() - 1L;
        Mono<Long> ttlSecondsMono = RedisKeyMetadataHelper.fetchPttlSeconds(commands, key);
        Mono<Long> lengthMono = commands.llen(key).defaultIfEmpty(DEFAULT_METRIC_ZERO);
        Mono<Long> memoryUsageMono = RedisKeyMetadataHelper.fetchMemoryUsage(commands, key);
        Mono<List<String>> itemsMono = commands.lrange(key, start, stop).collectList();

        return Mono.zip(ttlSecondsMono, lengthMono, memoryUsageMono, itemsMono)
                .map(tuple -> buildListKeyDetail(
                        key, query.limit(), start, tuple.getT1(), tuple.getT2(), tuple.getT3(), tuple.getT4()));
    }

    private static RedisListKeyDetail buildListKeyDetail(
            String key,
            int limit,
            long start,
            long ttlSeconds,
            long totalLength,
            long memoryUsageBytes,
            List<String> rawItems) {
        List<String> boundedItems = new ArrayList<>(rawItems.size());
        long accumulatedBytes = 0L;
        for (String item : rawItems) {
            long itemBytes = RedisKeyMetadataHelper.utf8ByteLength(item);
            if (!boundedItems.isEmpty()
                    && accumulatedBytes + itemBytes > RedisKeyMetadataHelper.MAX_COLLECTION_PAGE_BYTES) {
                break;
            }
            RedisKeyMetadataHelper.verifyHardPageByteLimit(key, accumulatedBytes + itemBytes);
            accumulatedBytes += itemBytes;
            boundedItems.add(item);
        }
        boolean hasMore = totalLength - start > boundedItems.size();
        return new RedisListKeyDetail(
                key,
                RedisDataType.LIST.value(),
                ttlSeconds,
                totalLength,
                memoryUsageBytes,
                start,
                limit,
                hasMore,
                List.copyOf(boundedItems));
    }
}
