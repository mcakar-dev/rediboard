package io.github.mcakardev.rediboard.service.strategy;

import io.github.mcakardev.rediboard.client.ReactiveRedisKeyClient;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class StringKeyDetailReaderStrategy implements KeyDetailReaderStrategy {

    private final ReactiveRedisKeyClient keyClient;

    @Override
    public RedisDataType supportedType() {
        return RedisDataType.STRING;
    }

    @Override
    public Mono<RedisStringKeyDetail> readDetail(ConnectionTarget target, KeyDetailQuery query) {
        return keyClient.getStringKey(target, query.key(), query.force());
    }
}
