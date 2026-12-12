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
    private static final String CONNECTION_POOL_KEY_TEMPLATE = "%s:%d/%d|ssl=%s|user=%s";
    private static final String SERVER_CACHE_KEY_TEMPLATE = "%s:%d|ssl=%s|user=%s";
    private static final String EMPTY_PASSWORD_MASK = "<empty>";
    private static final String REDACTED_PASSWORD_MASK = "<redacted>";
    private static final int MIN_DATABASE_INDEX = 0;
    private static final int MAX_DATABASE_INDEX = 15;
    private static final String INVALID_DATABASE_MESSAGE_TEMPLATE =
            "Database index must be between 0 and 15, got: %d";

    public ConnectionTarget {
        if (database < MIN_DATABASE_INDEX || database > MAX_DATABASE_INDEX) {
            throw new IllegalArgumentException(INVALID_DATABASE_MESSAGE_TEMPLATE.formatted(database));
        }
    }

    @Override
    public String toString() {
        return TO_STRING_TEMPLATE.formatted(
                name, host, port, username, maskPassword(password), database, ssl);
    }

    public String identityKey() {
        return IDENTITY_KEY_TEMPLATE.formatted(host, port, database);
    }

    public String connectionPoolKey() {
        return CONNECTION_POOL_KEY_TEMPLATE.formatted(
                host, port, database, ssl, StringUtils.defaultString(username));
    }

    public String serverCacheKey() {
        return SERVER_CACHE_KEY_TEMPLATE.formatted(
                host, port, ssl, StringUtils.defaultString(username));
    }

    public ConnectionTarget withDatabase(int targetDatabase) {
        if (targetDatabase == database) {
            return this;
        }
        return new ConnectionTarget(name, host, port, username, password, targetDatabase, ssl);
    }

    public static String maskPassword(String password) {
        return StringUtils.isBlank(password) ? EMPTY_PASSWORD_MASK : REDACTED_PASSWORD_MASK;
    }
}
