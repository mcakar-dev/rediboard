package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberWriteCommand;
import io.github.mcakardev.rediboard.model.dto.request.UpsertZSetMemberRequest;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.service.ZSetKeyService;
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
@RequestMapping("/api/instances/{instanceId}/databases/{db}/key/zset/members")
@RequiredArgsConstructor
public class ZSetKeyController {

    private final ZSetKeyService zSetKeyService;
    private final KeyMapper keyMapper;

    @PutMapping
    public Mono<CollectionMutationResponse> upsertMember(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @Valid @RequestBody UpsertZSetMemberRequest request) {
        ZSetMemberWriteCommand command =
                ZSetMemberWriteCommand.of(name, request.member(), request.score());
        return zSetKeyService.upsertMember(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }

    @DeleteMapping
    public Mono<CollectionMutationResponse> removeMember(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @RequestParam String member) {
        ZSetMemberRemoveCommand command = new ZSetMemberRemoveCommand(name, member);
        return zSetKeyService.removeMember(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }
}
