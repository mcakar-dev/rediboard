package io.github.mcakardev.rediboard.mapper;

import io.github.mcakardev.rediboard.model.domain.SavedView;
import io.github.mcakardev.rediboard.model.dto.response.SavedViewResponse;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

class SavedViewMapperTest {

    private final SavedViewMapper mapper = Mappers.getMapper(SavedViewMapper.class);

    @Test
    void givenSavedViewOrNull_whenToSavedViewResponse_thenMapsAllFieldsCorrectly() {
        Assertions.assertThat(mapper.toSavedViewResponse(null)).isNull();

        SavedView domainWithType = SavedView.builder()
                .id("active-sessions")
                .name("Active Sessions")
                .instanceId("local-redis")
                .database(1)
                .pattern("session:*")
                .excludePattern("session:*:expired")
                .type(RedisDataType.HASH)
                .columns(List.of("key", "type", "ttl"))
                .build();
        SavedViewResponse expectedWithType = new SavedViewResponse(
                "active-sessions",
                "Active Sessions",
                "local-redis",
                1,
                "session:*",
                "session:*:expired",
                "hash",
                List.of("key", "type", "ttl"));

        Assertions.assertThat(mapper.toSavedViewResponse(domainWithType))
                .usingRecursiveComparison()
                .isEqualTo(expectedWithType);

        SavedView domainWithNullType = SavedView.builder()
                .id("all-keys")
                .name("All Keys")
                .instanceId("local-redis")
                .database(0)
                .pattern("*")
                .excludePattern(null)
                .type(null)
                .columns(List.of("key"))
                .build();
        Assertions.assertThat(mapper.toSavedViewResponse(domainWithNullType).type()).isNull();
    }
}
