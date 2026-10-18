package io.github.mcakardev.rediboard.model.domain;

import org.apache.commons.lang3.StringUtils;

public record ConnectionTarget(
        String name,
        String host,
        int port,
        String username,
        String password,
        int database,
        boolean ssl) {

    private static final String TO_STRING_TEMPLATE =
            "ConnectionTarget[name=%s, host=%s, port=%d, username=%s, password=%s, database=%d, ssl=%s]";
    private static final String IDENTITY_KEY_TEMPLATE = "%s:%d/%d";
    private static final String EMPTY_PASSWORD_MASK = "<empty>";
    private static final String REDACTED_PASSWORD_MASK = "<redacted>";

    @Override
    public String toString() {
        return TO_STRING_TEMPLATE.formatted(
                name, host, port, username, maskPassword(password), database, ssl);
    }

    public String identityKey() {
        return IDENTITY_KEY_TEMPLATE.formatted(host, port, database);
    }

    public static String maskPassword(String password) {
        return StringUtils.isBlank(password) ? EMPTY_PASSWORD_MASK : REDACTED_PASSWORD_MASK;
    }
}
