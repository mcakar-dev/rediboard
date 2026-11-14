package io.github.mcakardev.rediboard.service;

import io.github.mcakardev.rediboard.model.domain.CreateSavedViewCommand;
import io.github.mcakardev.rediboard.model.domain.SavedView;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ViewService {

    Flux<SavedView> listViews();

    Mono<SavedView> createView(CreateSavedViewCommand command);

    Mono<Void> deleteView(String viewId);
}
