package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.dto.request.CreateStreamEntryRequest;
import io.github.mcakardev.rediboard.model.dto.response.StreamEntryCreatedResponse;
import io.github.mcakardev.rediboard.model.dto.response.StreamEntryResponse;
import io.github.mcakardev.rediboard.model.dto.response.StreamKeyDetailResponse;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class StreamDomainTest {

    private static final String STREAM_KEY = "events:orders";
    private static final String ENTRY_ID = "1700000000000-0";

    @Test
    void givenNullAndNonNullValues_whenConstructStreamDetailsAndResponses_thenCreatesDefensiveCopies() {
        StreamEntry nullFieldsEntry = new StreamEntry(" 1700000000000-0 ", null);
        StreamEntry populatedEntry = new StreamEntry(ENTRY_ID, Map.of("orderId", "101", "status", "CREATED"));

        RedisStreamKeyDetail nullDetail =
                new RedisStreamKeyDetail(STREAM_KEY, "stream", -1L, 0L, 128L, "-", "+", null, false, null);
        RedisStreamKeyDetail populatedDetail = new RedisStreamKeyDetail(
                STREAM_KEY, "stream", -1L, 1L, 128L, "-", "+", "1700000000001-0", true, List.of(populatedEntry));

        StreamEntryResponse nullFieldsResp = new StreamEntryResponse(ENTRY_ID, null);
        StreamEntryResponse populatedEntryResp = new StreamEntryResponse(ENTRY_ID, Map.of("orderId", "101"));
        StreamKeyDetailResponse nullStreamResp =
                new StreamKeyDetailResponse(STREAM_KEY, "stream", -1L, 0L, 128L, "-", "+", null, false, null);
        StreamKeyDetailResponse populatedStreamResp = new StreamKeyDetailResponse(
                STREAM_KEY,
                "stream",
                -1L,
                1L,
                128L,
                "-",
                "+",
                "1700000000001-0",
                true,
                List.of(populatedEntryResp));

        Assertions.assertThat(nullFieldsEntry.id()).isEqualTo(ENTRY_ID);
        Assertions.assertThat(nullFieldsEntry.fields()).isEmpty();
        Assertions.assertThat(populatedEntry.fields()).containsEntry("orderId", "101");
        Assertions.assertThat(nullDetail.value()).isEmpty();
        Assertions.assertThat(populatedDetail.value()).containsExactly(populatedEntry);
        Assertions.assertThat(nullFieldsResp.fields()).isEmpty();
        Assertions.assertThat(populatedEntryResp.fields()).containsEntry("orderId", "101");
        Assertions.assertThat(nullStreamResp.value()).isEmpty();
        Assertions.assertThat(populatedStreamResp.value()).containsExactly(populatedEntryResp);

        Assertions.assertThatThrownBy(() -> new StreamEntry(" ", Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stream entry ID must not be blank");
    }

    @Test
    void givenValidAndInvalidInputs_whenConstructStreamCommandsResultsAndRequests_thenValidatesAllFields() {
        StreamEntryWriteCommand autoIdCmd =
                new StreamEntryWriteCommand(STREAM_KEY, " ", Map.of("event", "order.created"));
        StreamEntryWriteCommand explicitIdCmd =
                new StreamEntryWriteCommand(STREAM_KEY, " 1700000000000-0 ", Map.of("event", "order.paid"));
        StreamEntryRemoveCommand removeCmd = new StreamEntryRemoveCommand(STREAM_KEY, " 1700000000000-0 ");
        StreamEntryCreatedResult createdResult = new StreamEntryCreatedResult(STREAM_KEY, ENTRY_ID);
        CreateStreamEntryRequest nullFieldsReq = new CreateStreamEntryRequest("*", null);
        CreateStreamEntryRequest validReq = new CreateStreamEntryRequest("*", Map.of("event", "order.created"));
        StreamEntryCreatedResponse createdResp = new StreamEntryCreatedResponse(STREAM_KEY, ENTRY_ID);

        Assertions.assertThat(autoIdCmd.id()).isEqualTo(StreamEntryWriteCommand.AUTO_GENERATE_ID);
        Assertions.assertThat(explicitIdCmd.id()).isEqualTo(ENTRY_ID);
        Assertions.assertThat(removeCmd.id()).isEqualTo(ENTRY_ID);
        Assertions.assertThat(createdResult.entryId()).isEqualTo(ENTRY_ID);
        Assertions.assertThat(nullFieldsReq.fields()).isNull();
        Assertions.assertThat(validReq.fields()).containsEntry("event", "order.created");
        Assertions.assertThat(createdResp.entryId()).isEqualTo(ENTRY_ID);

        Map<String, String> blankFieldKeyMap = Collections.singletonMap(" ", "val");
        Map<String, String> nullFieldValueMap = new HashMap<>();
        nullFieldValueMap.put("event", null);

        Assertions.assertThatThrownBy(
                        () -> new StreamEntryWriteCommand(StringUtils.EMPTY, "*", Map.of("event", "val")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new StreamEntryWriteCommand(STREAM_KEY, "*", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stream entry fields must not be empty");
        Assertions.assertThatThrownBy(() -> new StreamEntryWriteCommand(STREAM_KEY, "*", Map.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stream entry fields must not be empty");
        Assertions.assertThatThrownBy(() -> new StreamEntryWriteCommand(STREAM_KEY, "*", blankFieldKeyMap))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stream field name must not be blank");
        Assertions.assertThatThrownBy(() -> new StreamEntryWriteCommand(STREAM_KEY, "*", nullFieldValueMap))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stream field value must not be null");

        Map<String, String> oversizedFields = new HashMap<>();
        for (int index = 0; index <= StreamEntryWriteCommand.MAX_FIELDS_PER_ENTRY; index++) {
            oversizedFields.put("field" + index, "val");
        }
        Assertions.assertThatThrownBy(() -> new StreamEntryWriteCommand(STREAM_KEY, "*", oversizedFields))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stream entry field count must not exceed");

        Assertions.assertThatThrownBy(() -> new StreamEntryRemoveCommand(StringUtils.EMPTY, ENTRY_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new StreamEntryRemoveCommand(STREAM_KEY, " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stream entry ID must not be blank");

        Assertions.assertThatThrownBy(() -> new StreamEntryCreatedResult(StringUtils.EMPTY, ENTRY_ID))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new StreamEntryCreatedResult(STREAM_KEY, " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Stream entry ID must not be blank");
    }
}
