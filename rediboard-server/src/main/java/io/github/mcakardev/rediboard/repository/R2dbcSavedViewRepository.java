package io.github.mcakardev.rediboard.repository;

import io.github.mcakardev.rediboard.model.domain.CreateSavedViewCommand;
import io.github.mcakardev.rediboard.model.domain.SavedView;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.r2dbc.spi.Row;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import org.springframework.util.StreamUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.core.scheduler.Schedulers;

@Slf4j
@Repository
public class R2dbcSavedViewRepository implements SavedViewRepository {

    static final String SCHEMA_RESOURCE_PATH = "schema.sql";
    private static final String CREATE_TABLE_SQL = loadSchemaSql(SCHEMA_RESOURCE_PATH);
    private static final Duration SCHEMA_CACHE_TTL = Duration.ofDays(36500);
    static final Duration STORAGE_TIMEOUT = Duration.ofSeconds(5);

    private static final String SELECT_ALL_SQL = """
            SELECT id, name, instance_id, database_index, pattern, exclude_pattern, key_type, columns_csv
            FROM saved_views
            ORDER BY created_at ASC, id ASC
            """;

    private static final String INSERT_IF_UNDER_LIMIT_SQL = """
            INSERT INTO saved_views (
                id, name, instance_id, database_index, pattern, exclude_pattern, key_type, columns_csv, created_at
            )
            SELECT CAST(:id AS VARCHAR(128)),
                   CAST(:name AS VARCHAR(255)),
                   CAST(:instanceId AS VARCHAR(128)),
                   CAST(:databaseIndex AS INTEGER),
                   CAST(:pattern AS VARCHAR(512)),
                   CAST(:excludePattern AS VARCHAR(512)),
                   CAST(:keyType AS VARCHAR(32)),
                   CAST(:columnsCsv AS VARCHAR(512)),
                   CAST(:createdAt AS TIMESTAMP)
            WHERE (SELECT COUNT(*) FROM saved_views) < :maxViews
            """;

    private static final String DELETE_BY_ID_SQL = "DELETE FROM saved_views WHERE id = :id";

    private static final String COL_ID = "id";
    private static final String COL_NAME = "name";
    private static final String COL_INSTANCE_ID = "instance_id";
    private static final String COL_DATABASE_INDEX = "database_index";
    private static final String COL_PATTERN = "pattern";
    private static final String COL_EXCLUDE_PATTERN = "exclude_pattern";
    private static final String COL_KEY_TYPE = "key_type";
    private static final String COL_COLUMNS_CSV = "columns_csv";

    private static final String PARAM_ID = "id";
    private static final String PARAM_NAME = "name";
    private static final String PARAM_INSTANCE_ID = "instanceId";
    private static final String PARAM_DATABASE_INDEX = "databaseIndex";
    private static final String PARAM_PATTERN = "pattern";
    private static final String PARAM_EXCLUDE_PATTERN = "excludePattern";
    private static final String PARAM_KEY_TYPE = "keyType";
    private static final String PARAM_COLUMNS_CSV = "columnsCsv";
    private static final String PARAM_CREATED_AT = "createdAt";
    private static final String PARAM_MAX_VIEWS = "maxViews";

    private static final String COLUMNS_DELIMITER = ",";
    private static final String LOAD_SCHEMA_FAILURE_TEMPLATE = "Failed to load SQL schema from %s";
    private static final long ZERO_ROWS = 0L;

    private final DatabaseClient databaseClient;
    private final Mono<Void> schemaInitMono;
    private final AtomicReference<Mono<Void>> writeTail = new AtomicReference<>(Mono.empty());

    public R2dbcSavedViewRepository(DatabaseClient databaseClient) {
        this.databaseClient = databaseClient;
        this.schemaInitMono = Mono.defer(() -> databaseClient.sql(CREATE_TABLE_SQL).then())
                .subscribeOn(Schedulers.boundedElastic())
                .cache(val -> SCHEMA_CACHE_TTL, err -> Duration.ZERO, () -> SCHEMA_CACHE_TTL);
    }

    @Override
    public Flux<SavedView> findAll() {
        return schemaInitMono
                .thenMany(Flux.defer(() -> databaseClient
                        .sql(SELECT_ALL_SQL)
                        .map((row, metadata) -> mapRowToSavedView(row))
                        .all()))
                .timeout(STORAGE_TIMEOUT)
                .subscribeOn(Schedulers.boundedElastic())
                .onErrorResume(DataAccessException.class, ex -> {
                    log.warn("Saved views storage unavailable; returning empty list: {}", ex.getMessage());
                    return Flux.empty();
                })
                .onErrorResume(TimeoutException.class, ex -> {
                    log.warn("Saved views query timed out; returning empty list: {}", ex.getMessage());
                    return Flux.empty();
                });
    }

    @Override
    public Mono<Boolean> saveIfUnderLimit(SavedView savedView, long maxViews) {
        return serializeWrite(() -> schemaInitMono.then(Mono.defer(() -> {
            DatabaseClient.GenericExecuteSpec spec = databaseClient
                    .sql(INSERT_IF_UNDER_LIMIT_SQL)
                    .bind(PARAM_ID, savedView.id())
                    .bind(PARAM_NAME, savedView.name())
                    .bind(PARAM_INSTANCE_ID, savedView.instanceId())
                    .bind(PARAM_DATABASE_INDEX, savedView.database())
                    .bind(PARAM_PATTERN, savedView.pattern())
                    .bind(PARAM_COLUMNS_CSV, String.join(COLUMNS_DELIMITER, savedView.columns()))
                    .bind(PARAM_CREATED_AT, Instant.now())
                    .bind(PARAM_MAX_VIEWS, maxViews);
            spec = bindOptionalString(spec, PARAM_EXCLUDE_PATTERN, savedView.excludePattern());
            String rawType = savedView.type() != null ? savedView.type().value() : null;
            spec = bindOptionalString(spec, PARAM_KEY_TYPE, rawType);
            return spec.fetch()
                    .rowsUpdated()
                    .defaultIfEmpty(ZERO_ROWS)
                    .map(inserted -> inserted > ZERO_ROWS);
        })))
                .timeout(STORAGE_TIMEOUT)
                .subscribeOn(Schedulers.boundedElastic());
    }

    @Override
    public Mono<Boolean> deleteById(String id) {
        return serializeWrite(() -> schemaInitMono.then(Mono.defer(() -> databaseClient
                .sql(DELETE_BY_ID_SQL)
                .bind(PARAM_ID, id)
                .fetch()
                .rowsUpdated()
                .defaultIfEmpty(ZERO_ROWS)
                .map(updated -> updated > ZERO_ROWS))))
                .timeout(STORAGE_TIMEOUT)
                .subscribeOn(Schedulers.boundedElastic());
    }

    private <T> Mono<T> serializeWrite(Supplier<Mono<T>> operation) {
        return Mono.defer(() -> {
            Sinks.Empty<Void> currentDone = Sinks.empty();
            Mono<Void> previous = writeTail.getAndSet(currentDone.asMono());
            return previous
                    .then(Mono.defer(operation))
                    .doFinally(signalType -> previous
                            .doFinally(ignored -> currentDone.tryEmitEmpty())
                            .subscribe());
        });
    }

    private static DatabaseClient.GenericExecuteSpec bindOptionalString(
            DatabaseClient.GenericExecuteSpec spec, String parameter, String value) {
        if (value == null) {
            return spec.bindNull(parameter, String.class);
        }
        return spec.bind(parameter, value);
    }

    static String loadSchemaSql(String resourcePath) {
        try (InputStream stream = new ClassPathResource(resourcePath).getInputStream()) {
            return StreamUtils.copyToString(stream, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException(LOAD_SCHEMA_FAILURE_TEMPLATE.formatted(resourcePath), ex);
        }
    }

    static SavedView mapRowToSavedView(Row row) {
        String rawType = row.get(COL_KEY_TYPE, String.class);
        String columnsCsv = row.get(COL_COLUMNS_CSV, String.class);
        Integer databaseIndex = row.get(COL_DATABASE_INDEX, Integer.class);
        return SavedView.builder()
                .id(row.get(COL_ID, String.class))
                .name(row.get(COL_NAME, String.class))
                .instanceId(row.get(COL_INSTANCE_ID, String.class))
                .database(databaseIndex != null ? databaseIndex : CreateSavedViewCommand.DEFAULT_DATABASE)
                .pattern(row.get(COL_PATTERN, String.class))
                .excludePattern(row.get(COL_EXCLUDE_PATTERN, String.class))
                .type(RedisDataType.parseFilterType(rawType))
                .columns(parseColumnsCsv(columnsCsv))
                .build();
    }

    static List<String> parseColumnsCsv(String columnsCsv) {
        if (StringUtils.isBlank(columnsCsv)) {
            return CreateSavedViewCommand.DEFAULT_COLUMNS;
        }
        List<String> parsed = Arrays.stream(StringUtils.split(columnsCsv, COLUMNS_DELIMITER))
                .filter(StringUtils::isNotBlank)
                .map(String::trim)
                .toList();
        return parsed.isEmpty() ? CreateSavedViewCommand.DEFAULT_COLUMNS : parsed;
    }
}
