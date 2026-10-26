package io.github.mcakardev.rediboard.model.dto.request;

import java.util.List;

public record AddSetMembersRequest(
        List<String> members) {
}
