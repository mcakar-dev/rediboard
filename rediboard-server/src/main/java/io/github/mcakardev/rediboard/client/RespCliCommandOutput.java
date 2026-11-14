package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.lettuce.core.codec.StringCodec;
import io.lettuce.core.output.CommandOutput;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class RespCliCommandOutput extends CommandOutput<String, String, CliResultValue> {

    public static final int MAX_INITIAL_ARRAY_CAPACITY = 256;
    public static final int MAX_ARRAY_ELEMENTS = 1_000;
    private static final String TRUNCATED_ARRAY_NOTICE =
            "... (truncated after " + MAX_ARRAY_ELEMENTS + " elements; use SCAN/HSCAN/SSCAN/ZSCAN)";

    private final Deque<List<CliResultValue>> arrayStack = new ArrayDeque<>();

    public RespCliCommandOutput() {
        super(StringCodec.UTF8, CliResultValue.ofNil());
    }

    @Override
    public void set(ByteBuffer bytes) {
        if (bytes == null) {
            appendValue(CliResultValue.ofNil());
        } else {
            appendValue(CliResultValue.ofString(codec.decodeValue(bytes)));
        }
    }

    @Override
    public void setSingle(ByteBuffer bytes) {
        if (bytes == null) {
            appendValue(CliResultValue.ofNil());
        } else {
            appendValue(CliResultValue.ofStatus(codec.decodeValue(bytes)));
        }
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
    public void multi(int count) {
        if (count < 0) {
            appendValue(CliResultValue.ofNil());
        } else {
            arrayStack.push(new ArrayList<>(Math.min(count, MAX_INITIAL_ARRAY_CAPACITY)));
        }
    }

    @Override
    public void complete(int depth) {
        if (arrayStack.size() > depth) {
            List<CliResultValue> completed = arrayStack.pop();
            appendValue(CliResultValue.ofArray(completed));
        }
    }

    private void appendValue(CliResultValue value) {
        if (arrayStack.isEmpty()) {
            output = value;
            return;
        }
        List<CliResultValue> current = arrayStack.peek();
        if (current.size() < MAX_ARRAY_ELEMENTS) {
            current.add(value);
        } else if (current.size() == MAX_ARRAY_ELEMENTS) {
            current.add(CliResultValue.ofStatus(TRUNCATED_ARRAY_NOTICE));
        }
    }
}
