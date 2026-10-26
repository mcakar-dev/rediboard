package io.github.mcakardev.rediboard.service.strategy;

import io.github.mcakardev.rediboard.client.ReactiveRedisSetClient;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisSetKeyDetail;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class SetKeyDetailReaderStrategy implements KeyDetailReaderStrategy {

    private final ReactiveRedisSetClient setClient;

    @Override
    public RedisDataType supportedType() {
        return RedisDataType.SET;
    }

    @Override
    public Mono<RedisSetKeyDetail> readDetail(ConnectionTarget target, KeyDetailQuery query) {
        return setClient.getSetKey(target, query);
    }
}
