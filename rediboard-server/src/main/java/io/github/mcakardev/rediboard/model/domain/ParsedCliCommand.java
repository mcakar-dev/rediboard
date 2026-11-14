package io.github.mcakardev.rediboard.model.domain;

import java.util.List;
import java.util.Locale;
import org.apache.commons.lang3.StringUtils;

public record ParsedCliCommand(
        String rawCommand,
        String commandName,
        String subCommand,
        List<String> arguments,
        boolean acknowledgeWarning) {

    private static final String BLANK_COMMAND_MESSAGE = "CLI command must not be blank";

    public ParsedCliCommand {
        if (StringUtils.isBlank(rawCommand) || StringUtils.isBlank(commandName)) {
            throw new IllegalArgumentException(BLANK_COMMAND_MESSAGE);
        }
        rawCommand = rawCommand.trim();
        commandName = commandName.trim().toUpperCase(Locale.ROOT);
        subCommand = StringUtils.isBlank(subCommand) ? null : subCommand.trim().toUpperCase(Locale.ROOT);
        arguments = arguments == null ? List.of() : List.copyOf(arguments);
    }
}
