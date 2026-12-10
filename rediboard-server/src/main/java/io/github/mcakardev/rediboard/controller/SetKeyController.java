package io.github.mcakardev.rediboard.controller;

import io.github.mcakardev.rediboard.mapper.KeyMapper;
import io.github.mcakardev.rediboard.model.domain.SetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.SetMembersWriteCommand;
import io.github.mcakardev.rediboard.model.dto.request.AddSetMembersRequest;
import io.github.mcakardev.rediboard.model.dto.response.CollectionMutationResponse;
import io.github.mcakardev.rediboard.service.SetKeyService;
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
@RequestMapping("/api/instances/{instanceId}/databases/{db}/key/set/members")
@RequiredArgsConstructor
public class SetKeyController {

    private final SetKeyService setKeyService;
    private final KeyMapper keyMapper;

    @PostMapping
    public Mono<CollectionMutationResponse> addMembers(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @Valid @RequestBody AddSetMembersRequest request) {
        SetMembersWriteCommand command = new SetMembersWriteCommand(name, request.members());
        return setKeyService.addMembers(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }

    @DeleteMapping
    public Mono<CollectionMutationResponse> removeMember(
            @PathVariable String instanceId,
            @PathVariable int db,
            @RequestParam String name,
            @RequestParam String member) {
        SetMemberRemoveCommand command = new SetMemberRemoveCommand(name, member);
        return setKeyService.removeMember(instanceId, db, command).map(keyMapper::toCollectionMutationResponse);
    }
}
