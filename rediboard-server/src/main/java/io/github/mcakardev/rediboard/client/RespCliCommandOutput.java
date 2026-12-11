package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.output.CommandOutput;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Function;

public class RespCliCommandOutput extends CommandOutput<String, String, CliResultValue> {

    public static final int MAX_INITIAL_ARRAY_CAPACITY = 256;
    public static final int MAX_ARRAY_ELEMENTS = 1_000;
    public static final int MAX_TOTAL_NODES = 5_000;
    public static final int MAX_NESTING_DEPTH = 16;
    public static final int MAX_STRING_BYTES = 65_536;

    static final String TRUNCATED_ARRAY_NOTICE =
            "... (truncated after " + MAX_ARRAY_ELEMENTS + " elements; use SCAN/HSCAN/SSCAN/ZSCAN)";
    static final String TRUNCATED_TOTAL_NODES_NOTICE =
            "... (truncated after " + MAX_TOTAL_NODES + " total response nodes)";
    static final String TRUNCATED_DEPTH_NOTICE =
            "... (truncated beyond max nesting depth of " + MAX_NESTING_DEPTH + ")";
    static final String TRUNCATED_STRING_NOTICE =
            "... (truncated after " + MAX_STRING_BYTES + " bytes)";

    private final Deque<ArrayFrame> arrayStack = new ArrayDeque<>();
    private int logicalDepth;
    private int totalNodes;

    public RespCliCommandOutput() {
        super(StringCodec.UTF8, CliResultValue.ofNil());
    }

    @Override
    public void set(ByteBuffer bytes) {
        setScalarBytes(bytes, CliResultValue::ofString);
    }

    @Override
    public void setSingle(ByteBuffer bytes) {
        setScalarBytes(bytes, CliResultValue::ofStatus);
    }

    @Override
    public void set(long integer) {
        appendValue(CliResultValue.ofInteger(integer));
    }

    @Override
    public void set(double number) {
        appendValue(CliResultValue.ofDouble(number));
    }

    @Override
    public void set(boolean value) {
        appendValue(CliResultValue.ofStatus(Boolean.toString(value)));
    }

    @Override
    public void setBigNumber(ByteBuffer bytes) {
        setScalarBytes(bytes, CliResultValue::ofStatus);
    }

    @Override
    public void multi(int count) {
        if (count < 0) {
            appendValue(CliResultValue.ofNil());
            return;
        }
        if (arrayStack.size() < logicalDepth) {
            logicalDepth++;
            return;
        }
        if (logicalDepth >= MAX_NESTING_DEPTH) {
            appendValue(CliResultValue.ofStatus(TRUNCATED_DEPTH_NOTICE));
            logicalDepth++;
            return;
        }
        if (!arrayStack.isEmpty() && !canFrameAcceptValue(arrayStack.peek())) {
            logicalDepth++;
            return;
        }
        logicalDepth++;
        totalNodes++;
        arrayStack.push(new ArrayFrame(new ArrayList<>(Math.min(count, MAX_INITIAL_ARRAY_CAPACITY))));
    }

    @Override
    public void complete(int depth) {
        logicalDepth = depth;
        if (arrayStack.size() > depth) {
            ArrayFrame completed = arrayStack.pop();
            CliResultValue arrayValue = CliResultValue.ofArray(completed.elements);
            if (arrayStack.isEmpty()) {
                output = arrayValue;
            } else {
                arrayStack.peek().elements.add(arrayValue);
            }
        }
    }

    private String decodeBoundedString(ByteBuffer bytes) {
        if (bytes.remaining() <= MAX_STRING_BYTES) {
            return codec.decodeValue(bytes);
        }
        ByteBuffer limitedView = bytes.asReadOnlyBuffer();
        limitedView.limit(limitedView.position() + MAX_STRING_BYTES);
        return codec.decodeValue(limitedView) + TRUNCATED_STRING_NOTICE;
    }

    private void setScalarBytes(ByteBuffer bytes, Function<String, CliResultValue> factory) {
        if (!canAcceptIncomingValue()) {
            return;
        }
        CliResultValue value = bytes == null
                ? CliResultValue.ofNil()
                : factory.apply(decodeBoundedString(bytes));
        storeAcceptedValue(value);
    }

    private void appendValue(CliResultValue value) {
        if (canAcceptIncomingValue()) {
            storeAcceptedValue(value);
        }
    }

    private boolean canAcceptIncomingValue() {
        if (arrayStack.size() < logicalDepth) {
            return false;
        }
        return arrayStack.isEmpty() || canFrameAcceptValue(arrayStack.peek());
    }

    private void storeAcceptedValue(CliResultValue value) {
        totalNodes++;
        if (arrayStack.isEmpty()) {
            output = value;
        } else {
            arrayStack.peek().elements.add(value);
        }
    }

    private boolean canFrameAcceptValue(ArrayFrame current) {
        if (totalNodes >= MAX_TOTAL_NODES) {
            appendTruncationNotice(current, TRUNCATED_TOTAL_NODES_NOTICE);
            return false;
        }
        if (current.elements.size() >= MAX_ARRAY_ELEMENTS) {
            appendTruncationNotice(current, TRUNCATED_ARRAY_NOTICE);
            return false;
        }
        return true;
    }

    private static void appendTruncationNotice(ArrayFrame frame, String notice) {
        if (!frame.truncatedNoticeAdded) {
            frame.truncatedNoticeAdded = true;
            frame.elements.add(CliResultValue.ofStatus(notice));
        }
    }

    private static final class ArrayFrame {

        private final List<CliResultValue> elements;
        private boolean truncatedNoticeAdded;

        private ArrayFrame(List<CliResultValue> elements) {
            this.elements = elements;
        }
    }
}
