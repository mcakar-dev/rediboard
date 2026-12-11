package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class RespCliCommandOutputTest {

    @Test
    void givenOversizedBulkAndStatusStrings_whenDecoded_thenTruncatedAtMaxStringBytes() {
        String oversized = "a".repeat(RespCliCommandOutput.MAX_STRING_BYTES + 25);

        RespCliCommandOutput bulkOutput = new RespCliCommandOutput();
        bulkOutput.set(ByteBuffer.wrap(oversized.getBytes(StandardCharsets.UTF_8)));

        RespCliCommandOutput statusOutput = new RespCliCommandOutput();
        statusOutput.setSingle(ByteBuffer.wrap(oversized.getBytes(StandardCharsets.UTF_8)));

        CliResultValue.CliString decodedBulk = (CliResultValue.CliString) bulkOutput.get();
        CliResultValue.CliStatus decodedStatus = (CliResultValue.CliStatus) statusOutput.get();

        Assertions.assertThat(decodedBulk.value())
                .startsWith("a".repeat(RespCliCommandOutput.MAX_STRING_BYTES))
                .endsWith(RespCliCommandOutput.TRUNCATED_STRING_NOTICE)
                .hasSize(RespCliCommandOutput.MAX_STRING_BYTES
                        + RespCliCommandOutput.TRUNCATED_STRING_NOTICE.length());
        Assertions.assertThat(decodedStatus.value())
                .endsWith(RespCliCommandOutput.TRUNCATED_STRING_NOTICE);
    }

    @Test
    void givenDeeplyNestedArrays_whenExceedingMaxDepth_thenEmitsDepthNoticeWithoutCorruptingParent() {
        RespCliCommandOutput output = new RespCliCommandOutput();
        for (int depth = 0; depth < RespCliCommandOutput.MAX_NESTING_DEPTH; depth++) {
            output.multi(1);
        }

        output.multi(2);
        output.set(ByteBuffer.wrap("dropped-leaf".getBytes(StandardCharsets.UTF_8)));
        output.multi(-1);
        output.multi(1);
        output.set(42L);
        output.complete(RespCliCommandOutput.MAX_NESTING_DEPTH + 1);
        output.complete(RespCliCommandOutput.MAX_NESTING_DEPTH);

        output.set(ByteBuffer.wrap("sibling-ok".getBytes(StandardCharsets.UTF_8)));
        for (int depth = RespCliCommandOutput.MAX_NESTING_DEPTH - 1; depth >= 0; depth--) {
            output.complete(depth);
        }

        CliResultValue current = output.get();
        for (int depth = 0; depth < RespCliCommandOutput.MAX_NESTING_DEPTH - 1; depth++) {
            CliResultValue.CliArray array = (CliResultValue.CliArray) current;
            Assertions.assertThat(array.elements()).hasSize(1);
            current = array.elements().get(0);
        }
        CliResultValue.CliArray leafArray = (CliResultValue.CliArray) current;
        Assertions.assertThat(leafArray.elements())
                .containsExactly(
                        CliResultValue.ofStatus(RespCliCommandOutput.TRUNCATED_DEPTH_NOTICE),
                        CliResultValue.ofString("sibling-ok"));
    }

    @Test
    void givenManySiblingArrays_whenTotalNodesExceedLimit_thenEmitsTotalNodeNoticeOnce() {
        RespCliCommandOutput output = new RespCliCommandOutput();
        int batchCount = 6;
        int itemsPerBatch = 990;
        output.multi(batchCount + 1);

        for (int batch = 0; batch < batchCount; batch++) {
            output.multi(itemsPerBatch);
            for (int idx = 0; idx < itemsPerBatch; idx++) {
                output.set(idx);
            }
            output.complete(1);
        }
        output.multi(5);
        output.set(1L);
        output.complete(1);
        output.complete(0);

        CliResultValue.CliArray root = (CliResultValue.CliArray) output.get();
        List<CliResultValue> elements = root.elements();
        Assertions.assertThat(elements.get(elements.size() - 1))
                .isEqualTo(CliResultValue.ofStatus(RespCliCommandOutput.TRUNCATED_TOTAL_NODES_NOTICE));
        Assertions.assertThat(elements).hasSize(batchCount + 1);
        CliResultValue.CliArray sixthBatch = (CliResultValue.CliArray) elements.get(5);
        Assertions.assertThat(sixthBatch.elements())
                .endsWith(CliResultValue.ofStatus(RespCliCommandOutput.TRUNCATED_TOTAL_NODES_NOTICE));
    }

    @Test
    void givenArrayExceedingElementLimitWithNestedArray_whenCompleted_thenIgnoresNestedOverLimitItems() {
        RespCliCommandOutput output = new RespCliCommandOutput();
        output.multi(RespCliCommandOutput.MAX_ARRAY_ELEMENTS + 5);
        for (int idx = 0; idx < RespCliCommandOutput.MAX_ARRAY_ELEMENTS; idx++) {
            output.set(idx);
        }
        output.multi(1);
        output.set(9999L);
        output.complete(1);
        output.set(8888L);
        output.complete(0);

        CliResultValue.CliArray array = (CliResultValue.CliArray) output.get();
        Assertions.assertThat(array.elements())
                .hasSize(RespCliCommandOutput.MAX_ARRAY_ELEMENTS + 1)
                .endsWith(CliResultValue.ofStatus(RespCliCommandOutput.TRUNCATED_ARRAY_NOTICE));
    }

    @Test
    void givenSkippedDepthAndExhaustedBudgets_whenSetBulkOrStatus_thenSkipsDecodingBeforeDropping() {
        RespCliCommandOutput depthOutput = new RespCliCommandOutput();
        for (int depth = 0; depth < RespCliCommandOutput.MAX_NESTING_DEPTH; depth++) {
            depthOutput.multi(1);
        }
        depthOutput.multi(2);
        ByteBuffer skippedDepthBulk = ByteBuffer.wrap("ignored-bulk".getBytes(StandardCharsets.UTF_8));
        ByteBuffer skippedDepthStatus = ByteBuffer.wrap("ignored-status".getBytes(StandardCharsets.UTF_8));
        depthOutput.set(skippedDepthBulk);
        depthOutput.setSingle(skippedDepthStatus);
        Assertions.assertThat(skippedDepthBulk.position()).isZero();
        Assertions.assertThat(skippedDepthStatus.position()).isZero();
        depthOutput.complete(RespCliCommandOutput.MAX_NESTING_DEPTH);
        for (int depth = RespCliCommandOutput.MAX_NESTING_DEPTH - 1; depth >= 0; depth--) {
            depthOutput.complete(depth);
        }

        RespCliCommandOutput arrayCapOutput = new RespCliCommandOutput();
        arrayCapOutput.multi(RespCliCommandOutput.MAX_ARRAY_ELEMENTS + 2);
        for (int idx = 0; idx < RespCliCommandOutput.MAX_ARRAY_ELEMENTS; idx++) {
            arrayCapOutput.set(idx);
        }
        ByteBuffer overCapBulk = ByteBuffer.wrap("over-cap-bulk".getBytes(StandardCharsets.UTF_8));
        ByteBuffer overCapStatus = ByteBuffer.wrap("over-cap-status".getBytes(StandardCharsets.UTF_8));
        arrayCapOutput.set(overCapBulk);
        arrayCapOutput.setSingle(overCapStatus);
        arrayCapOutput.complete(0);

        Assertions.assertThat(overCapBulk.position()).isZero();
        Assertions.assertThat(overCapStatus.position()).isZero();
        CliResultValue.CliArray cappedArray = (CliResultValue.CliArray) arrayCapOutput.get();
        Assertions.assertThat(cappedArray.elements())
                .hasSize(RespCliCommandOutput.MAX_ARRAY_ELEMENTS + 1)
                .endsWith(CliResultValue.ofStatus(RespCliCommandOutput.TRUNCATED_ARRAY_NOTICE));
    }

    @Test
    void givenCompleteWithStaleDepth_whenStackSizeDoesNotExceedDepth_thenNoOp() {
        RespCliCommandOutput output = new RespCliCommandOutput();
        output.multi(1);
        output.set(1.5d);
        output.complete(1);
        output.complete(0);

        Assertions.assertThat(output.get())
                .isEqualTo(CliResultValue.ofArray(List.of(CliResultValue.ofDouble(1.5d))));
    }

    @Test
    void givenResp3BooleanAndBigNumber_whenDecoded_thenReturnsStatusValues() {
        RespCliCommandOutput output = new RespCliCommandOutput();
        output.multi(4);
        output.set(true);
        output.set(false);
        output.setBigNumber(ByteBuffer.wrap("123456789012345678901234567890".getBytes(StandardCharsets.UTF_8)));
        output.setBigNumber(null);
        output.complete(0);

        Assertions.assertThat(output.get())
                .isEqualTo(CliResultValue.ofArray(List.of(
                        CliResultValue.ofStatus("true"),
                        CliResultValue.ofStatus("false"),
                        CliResultValue.ofStatus("123456789012345678901234567890"),
                        CliResultValue.ofNil())));
    }
}
