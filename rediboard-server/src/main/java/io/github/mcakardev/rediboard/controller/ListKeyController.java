package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.ListElementRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementSetCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementsPushCommand;
import io.github.mcakardev.rediboard.model.dto.request.PushListElementsRequest;
import io.github.mcakardev.rediboard.model.dto.request.UpdateListElementRequest;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.service.ListKeyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/instances/{instanceId}/databases/{db}/key/list/elements")
@RequiredArgsConstructor
public class ListKeyController {

    private static final String DEFAULT_REMOVE_COUNT_PARAM = "1";

    private final ListKeyService listKeyService;
    private final KeyMapper keyMapper;

    @PostMapping
    public Mono<CollectionMutationResponse> pushElements(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @Valid @RequestBody PushListElementsRequest request) {
        ListElementsPushCommand command =
                ListElementsPushCommand.of(name, request.position(), request.values());
        return listKeyService.pushElements(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }

    @PutMapping
    public Mono<CollectionMutationResponse> setElementAtIndex(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @Valid @RequestBody UpdateListElementRequest request) {
        ListElementSetCommand command = new ListElementSetCommand(name, request.index(), request.value());
        return listKeyService.setElementAtIndex(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }

    @DeleteMapping
    public Mono<CollectionMutationResponse> removeElements(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @RequestParam String value,
            @RequestParam(defaultValue = DEFAULT_REMOVE_COUNT_PARAM) long count) {
        ListElementRemoveCommand command = new ListElementRemoveCommand(name, value, count);
        return listKeyService.removeElements(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }
}
