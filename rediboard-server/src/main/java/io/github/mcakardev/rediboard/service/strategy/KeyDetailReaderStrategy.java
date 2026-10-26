package io.github.mcakardev.rediboard.service.strategy;

import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeyDetail;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import reactor.core.publisher.Mono;

public interface KeyDetailReaderStrategy {

    RedisDataType supportedType();

    Mono<? extends RedisKeyDetail> readDetail(ConnectionTarget target, KeyDetailQuery query);
}
