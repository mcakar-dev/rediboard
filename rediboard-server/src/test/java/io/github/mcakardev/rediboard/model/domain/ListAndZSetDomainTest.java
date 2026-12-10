package io.github.mcakardev.rediboard.model.domain;

import io.github.mcakardev.rediboard.model.dto.request.PushListElementsRequest;
import io.github.mcakardev.rediboard.model.dto.request.UpdateListElementRequest;
import io.github.mcakardev.rediboard.model.dto.request.UpsertZSetMemberRequest;
import io.github.mcakardev.rediboard.model.dto.response.ListKeyDetailResponse;
import io.github.mcakardev.rediboard.model.dto.response.ScoredMemberResponse;
import io.github.mcakardev.rediboard.model.dto.response.ZSetKeyDetailResponse;
import io.github.mcakardev.rediboard.model.enums.ListPushPosition;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class ListAndZSetDomainTest {

    private static final String LIST_KEY = "jobs:pending";
    private static final String ZSET_KEY = "leaderboard:global";

    @Test
    void givenValidAndInvalidInputs_whenParseListPushPosition_thenResolvesOrThrows() {
        Assertions.assertThat(ListPushPosition.fromValue(" head ")).isEqualTo(ListPushPosition.HEAD);
        Assertions.assertThat(ListPushPosition.fromValue("TAIL")).isEqualTo(ListPushPosition.TAIL);

        Assertions.assertThatThrownBy(() -> ListPushPosition.fromValue(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List push position must not be blank");
        Assertions.assertThatThrownBy(() -> ListPushPosition.fromValue("MIDDLE"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported list push position: MIDDLE");
    }

    @Test
    void givenNullAndNonNullValues_whenConstructListAndZSetDetailsAndResponses_thenCreatesDefensiveCopies() {
        RedisListKeyDetail nullListDetail =
                new RedisListKeyDetail(LIST_KEY, "list", -1L, 0L, 64L, 0L, 100, false, null);
        RedisListKeyDetail populatedListDetail =
                new RedisListKeyDetail(LIST_KEY, "list", -1L, 2L, 64L, 0L, 100, false, List.of("a", "b"));
        ListKeyDetailResponse nullListResp =
                new ListKeyDetailResponse(LIST_KEY, "list", -1L, 0L, 64L, 0L, 100, false, null);
        ListKeyDetailResponse populatedListResp =
                new ListKeyDetailResponse(LIST_KEY, "list", -1L, 2L, 64L, 0L, 100, false, List.of("a", "b"));

        ScoredMember scoredMember = new ScoredMember("alice", 42.5);
        RedisZSetKeyDetail nullZSetDetail =
                new RedisZSetKeyDetail(ZSET_KEY, "zset", -1L, 0L, 96L, "0", false, null);
        RedisZSetKeyDetail populatedZSetDetail =
                new RedisZSetKeyDetail(ZSET_KEY, "zset", -1L, 1L, 96L, "0", false, List.of(scoredMember));
        ZSetKeyDetailResponse nullZSetResp =
                new ZSetKeyDetailResponse(ZSET_KEY, "zset", -1L, 0L, 96L, "0", false, null);
        ZSetKeyDetailResponse populatedZSetResp = new ZSetKeyDetailResponse(
                ZSET_KEY, "zset", -1L, 1L, 96L, "0", false, List.of(new ScoredMemberResponse("alice", 42.5)));

        Assertions.assertThat(nullListDetail.value()).isEmpty();
        Assertions.assertThat(populatedListDetail.value()).containsExactly("a", "b");
        Assertions.assertThat(nullListResp.value()).isEmpty();
        Assertions.assertThat(populatedListResp.value()).containsExactly("a", "b");

        Assertions.assertThat(nullZSetDetail.value()).isEmpty();
        Assertions.assertThat(populatedZSetDetail.value()).containsExactly(scoredMember);
        Assertions.assertThat(nullZSetResp.value()).isEmpty();
        Assertions.assertThat(populatedZSetResp.value()).hasSize(1);

        Assertions.assertThatThrownBy(() -> new ScoredMember(null, 1.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Sorted set member must not be null");
        Assertions.assertThatThrownBy(() -> new ScoredMember("alice", Double.NaN))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Sorted set score must be a finite number");
    }

    @Test
    void givenValidAndInvalidInputs_whenConstructListCommandsAndRequests_thenValidatesAllFields() {
        ListElementsPushCommand pushCmd = ListElementsPushCommand.of(LIST_KEY, "HEAD", List.of("job1", "job2"));
        ListElementSetCommand setCmd = new ListElementSetCommand(LIST_KEY, 1L, "job-updated");
        ListElementRemoveCommand removeCmd = new ListElementRemoveCommand(LIST_KEY, "job1", 1L);
        PushListElementsRequest nullPushReq = new PushListElementsRequest("HEAD", null);
        PushListElementsRequest validPushReq = new PushListElementsRequest("TAIL", List.of("job1"));
        UpdateListElementRequest updateReq = new UpdateListElementRequest(0L, "job0");

        Assertions.assertThat(pushCmd.position()).isEqualTo(ListPushPosition.HEAD);
        Assertions.assertThat(pushCmd.values()).containsExactly("job1", "job2");
        Assertions.assertThat(setCmd.index()).isEqualTo(1L);
        Assertions.assertThat(removeCmd.count()).isEqualTo(1L);
        Assertions.assertThat(nullPushReq.values()).isNull();
        Assertions.assertThat(validPushReq.values()).containsExactly("job1");
        Assertions.assertThat(updateReq.value()).isEqualTo("job0");

        Assertions.assertThatThrownBy(() -> new ListElementsPushCommand(StringUtils.EMPTY, ListPushPosition.HEAD, List.of("a")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new ListElementsPushCommand(LIST_KEY, null, List.of("a")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List push position must not be null");
        Assertions.assertThatThrownBy(() -> new ListElementsPushCommand(LIST_KEY, ListPushPosition.HEAD, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List values must not be empty");
        Assertions.assertThatThrownBy(() -> new ListElementsPushCommand(LIST_KEY, ListPushPosition.HEAD, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List values must not be empty");
        Assertions.assertThatThrownBy(
                        () -> new ListElementsPushCommand(LIST_KEY, ListPushPosition.HEAD, Arrays.asList("a", null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List element value must not be null");

        PushListElementsRequest nullElementPushReq = new PushListElementsRequest("HEAD", Arrays.asList("a", null));
        Assertions.assertThat(nullElementPushReq.values()).containsExactly("a", null);

        List<String> oversizedValues = Collections.nCopies(
                ListElementsPushCommand.MAX_BATCH_SIZE + 1, "a");
        Assertions.assertThatThrownBy(() -> new ListElementsPushCommand(LIST_KEY, ListPushPosition.HEAD, oversizedValues))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List push batch size must not exceed");

        Assertions.assertThatThrownBy(() -> new ListElementSetCommand(StringUtils.EMPTY, 0L, "a"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new ListElementSetCommand(LIST_KEY, 0L, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List element value must not be null");

        Assertions.assertThatThrownBy(() -> new ListElementRemoveCommand(StringUtils.EMPTY, "a", 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new ListElementRemoveCommand(LIST_KEY, null, 1L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("List element value must not be null");
    }

    @Test
    void givenValidAndInvalidInputs_whenConstructZSetCommandsAndRequests_thenValidatesAllFields() {
        ZSetMemberWriteCommand writeCmd = ZSetMemberWriteCommand.of(ZSET_KEY, "player:1", 150.5);
        ZSetMemberRemoveCommand removeCmd = new ZSetMemberRemoveCommand(ZSET_KEY, "player:1");
        UpsertZSetMemberRequest upsertReq = new UpsertZSetMemberRequest("player:1", 150.5);

        Assertions.assertThat(writeCmd.member()).isEqualTo("player:1");
        Assertions.assertThat(writeCmd.score()).isEqualTo(150.5);
        Assertions.assertThat(removeCmd.member()).isEqualTo("player:1");
        Assertions.assertThat(upsertReq.score()).isEqualTo(150.5);

        Assertions.assertThatThrownBy(() -> new ZSetMemberWriteCommand(StringUtils.EMPTY, "m", 1.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new ZSetMemberWriteCommand(ZSET_KEY, " ", 1.0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Sorted set member must not be blank");
        Assertions.assertThatThrownBy(() -> new ZSetMemberWriteCommand(ZSET_KEY, "m", Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Sorted set score must be a finite number");
        Assertions.assertThatThrownBy(() -> ZSetMemberWriteCommand.of(ZSET_KEY, "m", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Sorted set score must be a finite number");

        Assertions.assertThatThrownBy(() -> new ZSetMemberRemoveCommand(StringUtils.EMPTY, "m"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Key name must not be blank");
        Assertions.assertThatThrownBy(() -> new ZSetMemberRemoveCommand(ZSET_KEY, " "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Sorted set member must not be blank");
    }
}
