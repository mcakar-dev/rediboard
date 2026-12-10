package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.StreamEntryRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryWriteCommand;
import io.github.mcakardev.rediboard.model.dto.request.CreateStreamEntryRequest;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.model.dto.response.StreamEntryCreatedResponse;
import io.github.mcakardev.rediboard.service.StreamKeyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/instances/{instanceId}/databases/{db}/key/stream/entries")
@RequiredArgsConstructor
public class StreamKeyController {

    private final StreamKeyService streamKeyService;
    private final KeyMapper keyMapper;

    @PostMapping
    public Mono<StreamEntryCreatedResponse> addEntry(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @Valid @RequestBody CreateStreamEntryRequest request) {
        StreamEntryWriteCommand command = new StreamEntryWriteCommand(name, request.id(), request.fields());
        return streamKeyService.addEntry(instanceId, db, command).map(keyMapper::toStreamEntryCreatedResponse);
    }

    @DeleteMapping
    public Mono<CollectionMutationResponse> deleteEntry(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @RequestParam String id) {
        StreamEntryRemoveCommand command = new StreamEntryRemoveCommand(name, id);
        return streamKeyService.deleteEntry(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }
}
