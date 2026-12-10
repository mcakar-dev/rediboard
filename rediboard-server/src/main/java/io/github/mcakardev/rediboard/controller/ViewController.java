package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.SavedViewMapper;
import io.github.mcakardev.rediboard.model.domain.CreateSavedViewCommand;
import io.github.mcakardev.rediboard.model.dto.request.CreateSavedViewRequest;
import io.github.mcakardev.rediboard.model.dto.response.SavedViewResponse;
import io.github.mcakardev.rediboard.service.ViewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/views")
@RequiredArgsConstructor
public class ViewController {

    private final ViewService viewService;
    private final SavedViewMapper savedViewMapper;

    @GetMapping
    public Flux<SavedViewResponse> listViews() {
        return viewService.listViews().map(savedViewMapper::toSavedViewResponse);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<SavedViewResponse> createView(@Valid @RequestBody CreateSavedViewRequest request) {
        CreateSavedViewCommand command = CreateSavedViewCommand.of(
                request.name(),
                request.instanceId(),
                request.database(),
                request.pattern(),
                request.excludePattern(),
                request.type(),
                request.columns());
        return viewService.createView(command).map(savedViewMapper::toSavedViewResponse);
    }

    @DeleteMapping("/{viewId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> deleteView(@PathVariable String viewId) {
        return viewService.deleteView(viewId);
    }
}
