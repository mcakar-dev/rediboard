package io.github.mcakardev.rediboard.model.domain;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class HashAndSetDomainTest {

    private static final String SAMPLE_KEY = "user:1001:profile";

    @Test
    void givenValidParameters_whenCreateKeyDetailQuery_thenNormalizesCursorAndPattern() {
        KeyDetailQuery query = KeyDetailQuery.of(SAMPLE_KEY, false, "  ", 50, null);
        KeyDetailQuery expected = new KeyDetailQuery(
                SAMPLE_KEY,
                false,
                KeyDetailQuery.INITIAL_CURSOR,
                50,
                KeyDetailQuery.DEFAULT_PATTERN,
                KeyDetailQuery.DEFAULT_OFFSET,
                50,
                KeyDetailQuery.DEFAULT_STREAM_START,
                KeyDetailQuery.DEFAULT_STREAM_END);

        Assertions.assertThat(query).usingRecursiveComparison().isEqualTo(expected);
    }

    @Test
    void givenExplicitParameters_whenCreateKeyDetailQuery_thenTrimsCursorAndPattern() {
        KeyDetailQuery query = KeyDetailQuery.of(SAMPLE_KEY, true, " 42 ", 100, " email* ", 20L, 50);
        KeyDetailQuery streamQuery =
                KeyDetailQuery.of(SAMPLE_KEY, false, "0", 100, "*", 0L, 100, " 1700000000000-0 ", " 1700000009999-0 ");
        KeyDetailQuery blankStreamQuery =
                KeyDetailQuery.of(SAMPLE_KEY, false, "0", 100, "*", 0L, 100, " ", null);
        KeyDetailQuery stringQuery = KeyDetailQuery.forString(SAMPLE_KEY, true);

        Assertions.assertThat(query.cursor()).isEqualTo("42");
        Assertions.assertThat(query.pattern()).isEqualTo("email*");
        Assertions.assertThat(query.offset()).isEqualTo(20L);
        Assertions.assertThat(query.limit()).isEqualTo(50);
        Assertions.assertThat(streamQuery.start()).isEqualTo("1700000000000-0");
        Assertions.assertThat(streamQuery.end()).isEqualTo("1700000009999-0");
        Assertions.assertThat(blankStreamQuery.start()).isEqualTo(KeyDetailQuery.DEFAULT_STREAM_START);
        Assertions.assertThat(blankStreamQuery.end()).isEqualTo(KeyDetailQuery.DEFAULT_STREAM_END);
        Assertions.assertThat(stringQuery.force()).isTrue();
        Assertions.assertThat(stringQuery.cursor()).isEqualTo(KeyDetailQuery.INITIAL_CURSOR);
        Assertions.assertThat(stringQuery.count()).isEqualTo(KeyDetailQuery.DEFAULT_COUNT);
    }

    @Test
    void givenInvalidParameters_whenCreateKeyDetailQuery_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> KeyDetailQuery.of(StringUtils.EMPTY, false, "0", 10, "*"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> KeyDetailQuery.of(SAMPLE_KEY, false, "abc", 10, "*"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN cursor must be a non-negative integer");
        Assertions.assertThatThrownBy(() -> KeyDetailQuery.of(SAMPLE_KEY, false, "0", 0, "*"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN count must be between");
        Assertions.assertThatThrownBy(() -> KeyDetailQuery.of(SAMPLE_KEY, false, "0", 1001, "*"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SCAN count must be between");
        Assertions.assertThatThrownBy(() -> KeyDetailQuery.of(SAMPLE_KEY, false, "0", 10, "*", -1L, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List offset must be between");
        Assertions.assertThatThrownBy(
                        () -> KeyDetailQuery.of(SAMPLE_KEY, false, "0", 10, "*", KeyDetailQuery.MAX_OFFSET + 1L, 10))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List offset must be between");
        Assertions.assertThatThrownBy(() -> KeyDetailQuery.of(SAMPLE_KEY, false, "0", 10, "*", 0L, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List limit must be between");
        Assertions.assertThatThrownBy(() -> KeyDetailQuery.of(SAMPLE_KEY, false, "0", 10, "*", 0L, 1001))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List limit must be between");

        String oversizedKey = StringUtils.repeat('k', KeyDetailQuery.MAX_KEY_LENGTH + 1);
        String oversizedPattern = StringUtils.repeat('p', KeyDetailQuery.MAX_PATTERN_LENGTH + 1);
        String oversizedStreamId = StringUtils.repeat('1', KeyDetailQuery.MAX_STREAM_ID_LENGTH + 1);
        Assertions.assertThatThrownBy(() -> KeyDetailQuery.forString(oversizedKey, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key detail key length must not exceed");
        Assertions.assertThatThrownBy(() -> KeyDetailQuery.of(SAMPLE_KEY, false, "0", 10, oversizedPattern))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key detail pattern length must not exceed");
        Assertions.assertThatThrownBy(
                        () -> KeyDetailQuery.of(SAMPLE_KEY, false, "0", 10, "*", 0L, 10, oversizedStreamId, "+"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key detail start length must not exceed");
        Assertions.assertThatThrownBy(
                        () -> KeyDetailQuery.of(SAMPLE_KEY, false, "0", 10, "*", 0L, 10, "-", oversizedStreamId))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key detail end length must not exceed");
    }

    @Test
    void givenNullCollections_whenConstructHashAndSetKeyDetail_thenDefaultsToEmptyCollections() {
        RedisHashKeyDetail hashDetail = new RedisHashKeyDetail(
                SAMPLE_KEY, "hash", -1L, 0L, 64L, "0", false, null);
        RedisSetKeyDetail setDetail = new RedisSetKeyDetail(
                "user:1001:roles", "set", -1L, 0L, 64L, "0", false, null);

        Assertions.assertThat(hashDetail.value()).isEmpty();
        Assertions.assertThat(setDetail.value()).isEmpty();
    }

    @Test
    void givenNonNullCollections_whenConstructHashAndSetKeyDetail_thenCreatesImmutableCopies() {
        RedisHashKeyDetail hashDetail = new RedisHashKeyDetail(
                SAMPLE_KEY, "hash", -1L, 1L, 64L, "0", false, Map.of("name", "Alice"));
        RedisSetKeyDetail setDetail = new RedisSetKeyDetail(
                "user:1001:roles", "set", -1L, 1L, 64L, "0", false, List.of("ADMIN"));

        Assertions.assertThat(hashDetail.value()).containsEntry("name", "Alice");
        Assertions.assertThat(setDetail.value()).containsExactly("ADMIN");
    }

    @Test
    void givenValidAndInvalidInputs_whenConstructHashFieldCommands_thenValidatesFields() {
        HashFieldWriteCommand writeCommand = new HashFieldWriteCommand(SAMPLE_KEY, "email", "a@b.com");
        HashFieldDeleteCommand deleteCommand = new HashFieldDeleteCommand(SAMPLE_KEY, "email");

        Assertions.assertThat(writeCommand.field()).isEqualTo("email");
        Assertions.assertThat(writeCommand.value()).isEqualTo("a@b.com");
        Assertions.assertThat(deleteCommand.field()).isEqualTo("email");

        Assertions.assertThatThrownBy(() -> new HashFieldWriteCommand(StringUtils.EMPTY, "f", "v"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new HashFieldWriteCommand(SAMPLE_KEY, " ", "v"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Hash field name must not be blank");
        Assertions.assertThatThrownBy(() -> new HashFieldWriteCommand(SAMPLE_KEY, "f", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Hash field value must not be null");
        Assertions.assertThatThrownBy(() -> new HashFieldDeleteCommand(StringUtils.EMPTY, "f"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new HashFieldDeleteCommand(SAMPLE_KEY, " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Hash field name must not be blank");
    }

    @Test
    void givenValidAndInvalidInputs_whenConstructSetMemberCommands_thenValidatesMembers() {
        SetMembersWriteCommand writeCommand = new SetMembersWriteCommand("roles", List.of("ADMIN", "USER"));
        SetMemberRemoveCommand removeCommand = new SetMemberRemoveCommand("roles", "ADMIN");

        Assertions.assertThat(writeCommand.members()).containsExactly("ADMIN", "USER");
        Assertions.assertThat(removeCommand.member()).isEqualTo("ADMIN");

        Assertions.assertThatThrownBy(() -> new SetMembersWriteCommand(StringUtils.EMPTY, List.of("ADMIN")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new SetMembersWriteCommand("roles", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Set members list must not be empty");
        Assertions.assertThatThrownBy(() -> new SetMembersWriteCommand("roles", List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Set members list must not be empty");
        Assertions.assertThatThrownBy(() -> new SetMembersWriteCommand("roles", Arrays.asList("ADMIN", " ")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Set member must not be blank");

        List<String> oversizedMembers = Collections.nCopies(
                SetMembersWriteCommand.MAX_BATCH_SIZE + 1, "ADMIN");
        Assertions.assertThatThrownBy(() -> new SetMembersWriteCommand("roles", oversizedMembers))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Set add batch size must not exceed");
        Assertions.assertThatThrownBy(() -> new SetMemberRemoveCommand(StringUtils.EMPTY, "ADMIN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new SetMemberRemoveCommand("roles", " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Set member must not be blank");
    }
}
