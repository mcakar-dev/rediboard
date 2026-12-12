package io.github.mcakardev.rediboard.repository;

import io.github.mcakardev.rediboard.model.domain.SavedView;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SavedViewRepository {

    Flux<SavedView> findAll();

    Mono<Boolean> saveIfUnderLimit(SavedView savedView, long maxViews);

    Mono<Boolean> deleteById(String id);
}
