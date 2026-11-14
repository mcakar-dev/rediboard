package io.github.mcakardev.rediboard.util;

import io.github.mcakardev.rediboard.model.domain.ParsedCliCommand;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;

public final class CliCommandTokenizer {

    private static final String BLANK_COMMAND_MESSAGE = "CLI command must not be blank";
    private static final String UNTERMINATED_QUOTE_MESSAGE = "Unterminated quoted string in CLI command";
    private static final String TRAILING_ESCAPE_MESSAGE = "Trailing escape character in CLI command";
    private static final int MAX_COMMAND_LENGTH = 4096;
    private static final String COMMAND_TOO_LONG_TEMPLATE =
            "CLI command length must not exceed %d characters";

    private static final char DOUBLE_QUOTE = '"';
    private static final char SINGLE_QUOTE = '\'';
    private static final char BACKSLASH = '\\';
    private static final char NO_QUOTE = '\0';

    private CliCommandTokenizer() {}

    public static ParsedCliCommand parse(String rawCommand, boolean acknowledgeWarning) {
        if (StringUtils.isBlank(rawCommand)) {
            throw new IllegalArgumentException(BLANK_COMMAND_MESSAGE);
        }
        String trimmed = rawCommand.trim();
        if (trimmed.length() > MAX_COMMAND_LENGTH) {
            throw new IllegalArgumentException(COMMAND_TOO_LONG_TEMPLATE.formatted(MAX_COMMAND_LENGTH));
        }

        List<String> tokens = tokenize(trimmed);
        String commandName = tokens.get(0);
        String subCommand = tokens.size() > 1 ? tokens.get(1) : null;
        List<String> arguments = tokens.size() > 1 ? tokens.subList(1, tokens.size()) : List.of();
        return new ParsedCliCommand(trimmed, commandName, subCommand, arguments, acknowledgeWarning);
    }

    static List<String> tokenize(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char activeQuote = NO_QUOTE;
        boolean tokenStarted = false;
        boolean escaping = false;

        for (int index = 0; index < input.length(); index++) {
            char ch = input.charAt(index);
            if (escaping) {
                current.append(ch);
                escaping = false;
                tokenStarted = true;
            } else if (ch == BACKSLASH) {
                escaping = true;
                tokenStarted = true;
            } else if (activeQuote != NO_QUOTE) {
                if (ch == activeQuote) {
                    activeQuote = NO_QUOTE;
                } else {
                    current.append(ch);
                }
            } else if (ch == DOUBLE_QUOTE || ch == SINGLE_QUOTE) {
                activeQuote = ch;
                tokenStarted = true;
            } else if (Character.isWhitespace(ch)) {
                if (tokenStarted) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    tokenStarted = false;
                }
            } else {
                current.append(ch);
                tokenStarted = true;
            }
        }

        if (escaping) {
            throw new IllegalArgumentException(TRAILING_ESCAPE_MESSAGE);
        }
        if (activeQuote != NO_QUOTE) {
            throw new IllegalArgumentException(UNTERMINATED_QUOTE_MESSAGE);
        }
        if (tokenStarted) {
            tokens.add(current.toString());
        }
        return tokens;
    }
}
