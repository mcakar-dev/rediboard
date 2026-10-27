package io.github.mcakardev.rediboard.service.strategy;

import io.github.mcakardev.rediboard.client.ReactiveRedisZSetClient;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeyDetail;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class ZSetKeyDetailReaderStrategy implements KeyDetailReaderStrategy {

    private final ReactiveRedisZSetClient zSetClient;

    @Override
    public RedisDataType supportedType() {
        return RedisDataType.ZSET;
    }

    @Override
    public Mono<? extends RedisKeyDetail> readDetail(ConnectionTarget target, KeyDetailQuery query) {
        return zSetClient.getZSetKey(target, query);
    }
}
