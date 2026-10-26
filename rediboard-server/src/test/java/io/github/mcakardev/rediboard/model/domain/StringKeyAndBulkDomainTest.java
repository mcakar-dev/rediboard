package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.enums.BulkOperationType;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class StringKeyAndBulkDomainTest {

    @Test
    void givenValidParameters_whenCreateStringKeyWriteCommand_thenReturnsCommand() {
        StringKeyWriteCommand command = StringKeyWriteCommand.forCreate("session:1", "string", "payload", 120L);

        Assertions.assertThat(command.key()).isEqualTo("session:1");
        Assertions.assertThat(command.value()).isEqualTo("payload");
        Assertions.assertThat(command.ttl()).isEqualTo(120L);
    }

    @Test
    void givenBlankOrNullType_whenCreateStringKeyWriteCommand_thenDefaultsToStringAndReturnsCommand() {
        StringKeyWriteCommand withNullType = StringKeyWriteCommand.forCreate("session:1", null, "payload", null);
        StringKeyWriteCommand withBlankType =
                StringKeyWriteCommand.forCreate("session:1", "  ", "payload", StringKeyWriteCommand.PERSISTENT_TTL);

        Assertions.assertThat(withNullType.ttl()).isNull();
        Assertions.assertThat(withBlankType.ttl()).isEqualTo(StringKeyWriteCommand.PERSISTENT_TTL);
    }

    @Test
    void givenNonStringType_whenCreateStringKeyWriteCommand_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> StringKeyWriteCommand.forCreate("user:1", "hash", "value", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Only 'string' key creation is supported");
    }

    @Test
    void givenBlankKey_whenConstructStringKeyWriteCommand_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> new StringKeyWriteCommand(StringUtils.EMPTY, "val", 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
    }

    @Test
    void givenNullValue_whenConstructStringKeyWriteCommand_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> new StringKeyWriteCommand("session:1", null, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key value must not be null");
    }

    @Test
    void givenZeroOrInvalidNegativeTtl_whenConstructStringKeyWriteCommand_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> new StringKeyWriteCommand("session:1", "val", 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("TTL must be a positive number");
        Assertions.assertThatThrownBy(() -> new StringKeyWriteCommand("session:1", "val", -5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("TTL must be a positive number");
    }

    @Test
    void givenValidDeleteBulkOperationWithDuplicatesAndBlanks_whenConstruct_thenSanitizesAndDeduplicatesKeys() {
        BulkKeyOperationCommand command = BulkKeyOperationCommand.of(
                "delete", Arrays.asList("k1", "  ", null, "k2", "k1"), null);

        Assertions.assertThat(command.operation()).isEqualTo(BulkOperationType.DELETE);
        Assertions.assertThat(command.keys()).containsExactly("k1", "k2");
        Assertions.assertThat(command.ttl()).isNull();
    }

    @Test
    void givenSetTtlOperationWithValidTtl_whenConstruct_thenReturnsCommand() {
        BulkKeyOperationCommand command = BulkKeyOperationCommand.of("SET_TTL", List.of("k1"), 60L);

        Assertions.assertThat(command.operation()).isEqualTo(BulkOperationType.SET_TTL);
        Assertions.assertThat(command.ttl()).isEqualTo(60L);
    }

    @Test
    void givenSetTtlOperationWithNullOrNonPositiveTtl_whenConstruct_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> BulkKeyOperationCommand.of("SET_TTL", List.of("k1"), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SET_TTL bulk operation requires a positive ttl");
        Assertions.assertThatThrownBy(() -> BulkKeyOperationCommand.of("SET_TTL", List.of("k1"), 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("SET_TTL bulk operation requires a positive ttl");
    }

    @Test
    void givenNullOperationOrNullOrEmptyOrBlankOnlyKeys_whenConstructBulkCommand_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> new BulkKeyOperationCommand(null, List.of("k1"), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("operation must not be null");
        Assertions.assertThatThrownBy(() -> new BulkKeyOperationCommand(BulkOperationType.DELETE, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one non-blank key");
        Assertions.assertThatThrownBy(() -> new BulkKeyOperationCommand(BulkOperationType.DELETE, List.of(), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one non-blank key");
        Assertions.assertThatThrownBy(
                        () -> new BulkKeyOperationCommand(BulkOperationType.DELETE, List.of("  "), null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least one non-blank key");
    }

    @Test
    void givenKeysExceedingMaxBulkKeys_whenConstructBulkCommand_thenThrowsIllegalArgumentException() {
        List<String> oversizedKeys = IntStream.rangeClosed(1, BulkKeyOperationCommand.MAX_BULK_KEYS + 1)
                .mapToObj(index -> "key:" + index)
                .toList();

        Assertions.assertThatThrownBy(
                        () -> new BulkKeyOperationCommand(BulkOperationType.DELETE, oversizedKeys, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exceeds maximum permitted key limit of 1000 keys");
    }

    @Test
    void givenBlankOrUnsupportedBulkOperation_whenFromValue_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> BulkOperationType.fromValue(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("must not be blank");
        Assertions.assertThatThrownBy(() -> BulkOperationType.fromValue("DROP_ALL"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported bulk operation: DROP_ALL");
    }
}
