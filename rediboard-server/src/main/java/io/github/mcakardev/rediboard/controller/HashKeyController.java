package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.HashFieldDeleteCommand;
import io.github.mcakardev.rediboard.model.domain.HashFieldWriteCommand;
import io.github.mcakardev.rediboard.model.dto.request.UpsertHashFieldRequest;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.service.HashKeyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/instances/{instanceId}/databases/{db}/key/hash/fields")
@RequiredArgsConstructor
public class HashKeyController {

    private final HashKeyService hashKeyService;
    private final KeyMapper keyMapper;

    @PutMapping
    public Mono<CollectionMutationResponse> upsertField(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @Valid @RequestBody UpsertHashFieldRequest request) {
        HashFieldWriteCommand command = new HashFieldWriteCommand(name, request.field(), request.value());
        return hashKeyService.upsertField(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }

    @DeleteMapping
    public Mono<CollectionMutationResponse> deleteField(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @RequestParam String field) {
        HashFieldDeleteCommand command = new HashFieldDeleteCommand(name, field);
        return hashKeyService.deleteField(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }
}
