package io.github.mcakardev.rediboard.repository;

import io.github.mcakardev.rediboard.model.domain.SavedView;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SavedViewRepository {

    Flux<SavedView> findAll();

    Mono<Long> count();

    Mono<SavedView> save(SavedView savedView);

    Mono<Boolean> deleteById(String id);
}
