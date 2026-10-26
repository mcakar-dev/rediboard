package io.github.mcakardev.rediboard.service.strategy;

import io.github.mcakardev.rediboard.client.ReactiveRedisHashClient;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisHashKeyDetail;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class HashKeyDetailReaderStrategy implements KeyDetailReaderStrategy {

    private final ReactiveRedisHashClient hashClient;

    @Override
    public RedisDataType supportedType() {
        return RedisDataType.HASH;
    }

    @Override
    public Mono<RedisHashKeyDetail> readDetail(ConnectionTarget target, KeyDetailQuery query) {
        return hashClient.getHashKey(target, query);
    }
}
