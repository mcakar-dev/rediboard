package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.exception.SavedViewNotFoundException;
import io.github.mcakardev.rediboard.model.dto.response.SavedViewResponse;
import io.github.mcakardev.rediboard.model.enums.ErrorCode;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class SavedViewDomainTest {

    private static final String VIEW_ID = "active-sessions";
    private static final String VIEW_NAME = " Active Sessions ";
    private static final String TRIMMED_NAME = "Active Sessions";
    private static final String INSTANCE_ID = " local-redis ";
    private static final String TRIMMED_INSTANCE_ID = "local-redis";
    private static final int VALID_DB = 2;

    @Test
    void givenSavedViewAndSavedViewResponseWithNullOrMutableColumns_whenConstruct_thenCreatesImmutableColumns() {
        List<String> mutableColumns = new ArrayList<>(List.of("key", "ttl"));
        SavedView savedView = SavedView.builder()
                .id(VIEW_ID)
                .name(TRIMMED_NAME)
                .instanceId(TRIMMED_INSTANCE_ID)
                .database(VALID_DB)
                .pattern("session:*")
                .excludePattern("*:temp")
                .type(RedisDataType.STRING)
                .columns(mutableColumns)
                .build();
        mutableColumns.clear();

        Assertions.assertThat(savedView.columns()).containsExactly("key", "ttl");
        Assertions.assertThatThrownBy(() -> savedView.columns().add("size"))
                .isInstanceOf(UnsupportedOperationException.class);

        SavedView nullColsView = SavedView.builder().id(VIEW_ID).columns(null).build();
        Assertions.assertThat(nullColsView.columns()).isEmpty();

        SavedViewResponse responseWithNullCols = new SavedViewResponse(
                VIEW_ID, TRIMMED_NAME, TRIMMED_INSTANCE_ID, VALID_DB, "*", null, null, null);
        Assertions.assertThat(responseWithNullCols.columns()).isEmpty();

        SavedViewResponse responseWithCols = new SavedViewResponse(
                VIEW_ID, TRIMMED_NAME, TRIMMED_INSTANCE_ID, VALID_DB, "*", null, "string", List.of("key"));
        Assertions.assertThat(responseWithCols.columns()).containsExactly("key");
    }

    @Test
    void givenValidAndDefaultInputs_whenCreateSavedViewCommandOf_thenNormalizesFields() {
        CreateSavedViewCommand customCommand = CreateSavedViewCommand.of(
                VIEW_NAME,
                INSTANCE_ID,
                VALID_DB,
                " session:* ",
                " session:*:expired ",
                " string ",
                List.of(" key ", "ttl", "key", StringUtils.EMPTY));

        Assertions.assertThat(customCommand.name()).isEqualTo(TRIMMED_NAME);
        Assertions.assertThat(customCommand.instanceId()).isEqualTo(TRIMMED_INSTANCE_ID);
        Assertions.assertThat(customCommand.database()).isEqualTo(VALID_DB);
        Assertions.assertThat(customCommand.pattern()).isEqualTo("session:*");
        Assertions.assertThat(customCommand.excludePattern()).isEqualTo("session:*:expired");
        Assertions.assertThat(customCommand.type()).isEqualTo(RedisDataType.STRING);
        Assertions.assertThat(customCommand.columns()).containsExactly("key", "ttl");

        CreateSavedViewCommand defaultCommand = CreateSavedViewCommand.of(
                TRIMMED_NAME,
                TRIMMED_INSTANCE_ID,
                null,
                StringUtils.EMPTY,
                StringUtils.EMPTY,
                null,
                null);

        Assertions.assertThat(defaultCommand.database()).isEqualTo(CreateSavedViewCommand.DEFAULT_DATABASE);
        Assertions.assertThat(defaultCommand.pattern()).isEqualTo(KeyScanQuery.DEFAULT_PATTERN);
        Assertions.assertThat(defaultCommand.excludePattern()).isNull();
        Assertions.assertThat(defaultCommand.type()).isNull();
        Assertions.assertThat(defaultCommand.columns()).isEqualTo(CreateSavedViewCommand.DEFAULT_COLUMNS);

        CreateSavedViewCommand emptyColsCommand = CreateSavedViewCommand.of(
                TRIMMED_NAME,
                TRIMMED_INSTANCE_ID,
                0,
                "*",
                null,
                null,
                List.of(StringUtils.EMPTY, "   "));
        Assertions.assertThat(emptyColsCommand.columns()).isEqualTo(CreateSavedViewCommand.DEFAULT_COLUMNS);

        CreateSavedViewCommand zeroColsCommand = CreateSavedViewCommand.of(
                TRIMMED_NAME,
                TRIMMED_INSTANCE_ID,
                0,
                "*",
                null,
                null,
                List.of());
        Assertions.assertThat(zeroColsCommand.columns()).isEqualTo(CreateSavedViewCommand.DEFAULT_COLUMNS);
    }

    @Test
    void givenInvalidInputs_whenConstructCreateSavedViewCommand_thenThrowsIllegalArgumentException() {
        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        StringUtils.EMPTY, TRIMMED_INSTANCE_ID, 0, "*", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view name must not be blank");

        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        TRIMMED_NAME, StringUtils.EMPTY, 0, "*", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view instanceId must not be blank");

        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        TRIMMED_NAME, TRIMMED_INSTANCE_ID, -1, "*", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view database must be between 0 and 15");

        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        TRIMMED_NAME, TRIMMED_INSTANCE_ID, 16, "*", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view database must be between 0 and 15");

        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        TRIMMED_NAME, TRIMMED_INSTANCE_ID, 0, "*", null, RedisDataType.NONE, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported Redis data type filter: none");

        String longName = StringUtils.repeat('n', CreateSavedViewCommand.MAX_NAME_LENGTH + 1);
        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        longName, TRIMMED_INSTANCE_ID, 0, "*", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view name must not exceed 255 characters");

        String longInstanceId = StringUtils.repeat('i', CreateSavedViewCommand.MAX_INSTANCE_ID_LENGTH + 1);
        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        TRIMMED_NAME, longInstanceId, 0, "*", null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view instanceId must not exceed 128 characters");

        String longPattern = StringUtils.repeat('p', CreateSavedViewCommand.MAX_PATTERN_LENGTH + 1);
        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        TRIMMED_NAME, TRIMMED_INSTANCE_ID, 0, longPattern, null, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view pattern must not exceed 512 characters");

        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        TRIMMED_NAME, TRIMMED_INSTANCE_ID, 0, "*", longPattern, null, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view excludePattern must not exceed 512 characters");

        String longColumn = StringUtils.repeat('c', CreateSavedViewCommand.MAX_COLUMNS_CSV_LENGTH + 1);
        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        TRIMMED_NAME, TRIMMED_INSTANCE_ID, 0, "*", null, null, List.of(longColumn)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view columns must not exceed 512 characters");

        Assertions.assertThatThrownBy(() -> new CreateSavedViewCommand(
                        TRIMMED_NAME, TRIMMED_INSTANCE_ID, 0, "*", null, null, List.of("key,ttl")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Saved view column names must not contain commas");
    }

    @Test
    void givenSavedViewNotFoundException_whenInspect_thenContainsExpectedStatusCodeAndErrorCode() {
        SavedViewNotFoundException exception = new SavedViewNotFoundException(VIEW_ID);
        Assertions.assertThat(exception.getHttpStatus()).isEqualTo(HttpStatus.NOT_FOUND);
        Assertions.assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.VIEW_NOT_FOUND);
        Assertions.assertThat(exception.getMessage()).contains(VIEW_ID);
    }
}
