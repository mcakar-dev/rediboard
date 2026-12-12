package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisStreamKeyDetail;
import io.github.mcakardev.rediboard.model.domain.StreamEntry;
import io.github.mcakardev.rediboard.model.domain.StreamEntryCreatedResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryWriteCommand;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.lettuce.core.Limit;
import io.lettuce.core.Range;
import io.lettuce.core.RedisCommandExecutionException;
import io.lettuce.core.StreamMessage;
import io.lettuce.core.XAddArgs;
import io.lettuce.core.api.reactive.RedisReactiveCommands;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class LettuceReactiveRedisStreamClient implements ReactiveRedisStreamClient {

    private static final long DEFAULT_METRIC_ZERO = RedisKeyMetadataHelper.DEFAULT_METRIC_ZERO;
    private static final String INVALID_STREAM_MARKER = "invalid stream";
    private static final String XADD_ID_MARKER = "id specified in xadd";
    private static final String INVALID_STREAM_ENTRY_TEMPLATE =
            "Invalid stream entry ID '%s' for key '%s'";
    private static final String INVALID_STREAM_RANGE_TEMPLATE =
            "Invalid stream range '%s' - '%s' for key '%s'";

    private final RedisConnectionManager connectionManager;

    @Override
    public Mono<RedisStreamKeyDetail> getStreamKey(ConnectionTarget target, KeyDetailQuery query) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> fetchStreamKeyDetail(commands, query));
    }

    @Override
    public Mono<StreamEntryCreatedResult> addEntry(
            ConnectionTarget target, StreamEntryWriteCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.STREAM)
                        .then(Mono.defer(() -> executeXAdd(commands, command)))
                        .onErrorMap(
                                LettuceReactiveRedisStreamClient::isInvalidStreamIdError,
                                ex -> new IllegalArgumentException(
                                        INVALID_STREAM_ENTRY_TEMPLATE.formatted(command.id(), command.key()), ex))
                        .map(entryId -> new StreamEntryCreatedResult(command.key(), entryId)));
    }

    @Override
    public Mono<CollectionMutationResult> deleteEntry(
            ConnectionTarget target, StreamEntryRemoveCommand command) {
        return connectionManager
                .getConnection(target)
                .flatMap(commands -> RedisKeyMetadataHelper.validateKeyType(
                                commands, command.key(), RedisDataType.STREAM)
                        .then(Mono.defer(() -> commands.xdel(command.key(), command.id())))
                        .defaultIfEmpty(DEFAULT_METRIC_ZERO)
                        .map(removedCount -> new CollectionMutationResult(command.key(), removedCount)));
    }

    private static boolean isInvalidStreamIdError(Throwable ex) {
        if (!(ex instanceof RedisCommandExecutionException) || ex.getMessage() == null) {
            return false;
        }
        String normalized = ex.getMessage().toLowerCase(Locale.ROOT);
        return normalized.contains(INVALID_STREAM_MARKER) || normalized.contains(XADD_ID_MARKER);
    }

    private static Mono<String> executeXAdd(
            RedisReactiveCommands<String, String> commands, StreamEntryWriteCommand command) {
        if (StreamEntryWriteCommand.AUTO_GENERATE_ID.equals(command.id())) {
            return commands.xadd(command.key(), command.fields());
        }
        return commands.xadd(command.key(), new XAddArgs().id(command.id()), command.fields());
    }

    private static Mono<RedisStreamKeyDetail> fetchStreamKeyDetail(
            RedisReactiveCommands<String, String> commands, KeyDetailQuery query) {
        String key = query.key();
        int pageSize = query.count();
        Range<String> range = Range.create(query.start(), query.end());
        Limit limit = Limit.from(pageSize + 1L);

        Mono<Long> ttlSecondsMono = RedisKeyMetadataHelper.fetchPttlSeconds(commands, key);
        Mono<Long> lengthMono = commands.xlen(key).defaultIfEmpty(DEFAULT_METRIC_ZERO);
        Mono<Long> memoryUsageMono = RedisKeyMetadataHelper.fetchMemoryUsage(commands, key);
        Mono<List<StreamMessage<String, String>>> rawMessagesMono = commands
                .xrange(key, range, limit)
                .collectList()
                .onErrorMap(
                        LettuceReactiveRedisStreamClient::isInvalidStreamIdError,
                        ex -> new IllegalArgumentException(
                                INVALID_STREAM_RANGE_TEMPLATE.formatted(query.start(), query.end(), key), ex));

        return Mono.zip(ttlSecondsMono, lengthMono, memoryUsageMono, rawMessagesMono)
                .map(tuple -> buildStreamKeyDetail(
                        key,
                        query.start(),
                        query.end(),
                        pageSize,
                        tuple.getT1(),
                        tuple.getT2(),
                        tuple.getT3(),
                        tuple.getT4()));
    }

    private static RedisStreamKeyDetail buildStreamKeyDetail(
            String key,
            String start,
            String end,
            int pageSize,
            long ttlSeconds,
            long totalLength,
            long memoryUsageBytes,
            List<StreamMessage<String, String>> rawMessages) {
        List<StreamEntry> keptEntries = new ArrayList<>(Math.min(rawMessages.size(), pageSize));
        long accumulatedBytes = 0L;
        boolean hasMore = false;
        String nextId = null;

        for (StreamMessage<String, String> message : rawMessages) {
            if (keptEntries.size() >= pageSize) {
                hasMore = true;
                nextId = message.getId();
                break;
            }
            long entryBytes = calculateEntryBytes(message);
            if (!keptEntries.isEmpty()
                    && accumulatedBytes + entryBytes > RedisKeyMetadataHelper.MAX_COLLECTION_PAGE_BYTES) {
                hasMore = true;
                nextId = message.getId();
                break;
            }
            RedisKeyMetadataHelper.verifyHardPageByteLimit(key, accumulatedBytes + entryBytes);
            accumulatedBytes += entryBytes;
            keptEntries.add(new StreamEntry(message.getId(), message.getBody()));
        }

        return new RedisStreamKeyDetail(
                key,
                RedisDataType.STREAM.value(),
                ttlSeconds,
                totalLength,
                memoryUsageBytes,
                start,
                end,
                nextId,
                hasMore,
                List.copyOf(keptEntries));
    }

    private static long calculateEntryBytes(StreamMessage<String, String> message) {
        long bytes = RedisKeyMetadataHelper.utf8ByteLength(message.getId());
        for (Map.Entry<String, String> field : message.getBody().entrySet()) {
            bytes += RedisKeyMetadataHelper.utf8ByteLength(field.getKey());
            bytes += RedisKeyMetadataHelper.utf8ByteLength(field.getValue());
        }
        return bytes;
    }
}
