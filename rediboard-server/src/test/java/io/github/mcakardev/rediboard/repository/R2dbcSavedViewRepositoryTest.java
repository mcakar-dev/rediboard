package io.github.mcakardev.rediboard.repository;

import io.github.mcakardev.rediboard.model.domain.CreateSavedViewCommand;
import io.github.mcakardev.rediboard.model.domain.SavedView;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.Row;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

class R2dbcSavedViewRepositoryTest {

    private static final String IN_MEMORY_R2DBC_URL =
            "r2dbc:h2:mem:///rediboard_saved_views_test;DB_CLOSE_DELAY=-1";
    private static final long DEFAULT_TEST_LIMIT = 200L;
    private static final long SMALL_TEST_LIMIT = 3L;
    private static final int CONCURRENT_ATTEMPTS = 20;
    private static final int CONCURRENT_ROUNDS = 5;

    private DatabaseClient databaseClient;
    private R2dbcSavedViewRepository repository;

    @BeforeEach
    void setUp() {
        ConnectionFactory connectionFactory = ConnectionFactories.get(IN_MEMORY_R2DBC_URL);
        databaseClient = DatabaseClient.create(connectionFactory);
        databaseClient.sql("DROP TABLE IF EXISTS saved_views").then().block();
        repository = new R2dbcSavedViewRepository(databaseClient);
    }

    @Test
    void givenSavedViewsWithAndWithoutOptionalFields_whenSaveIfUnderLimitFindAllAndDelete_thenPersistsAndDeletesAccurately() {
        SavedView firstView = SavedView.builder()
                .id("active-sessions-11111111")
                .name("Active Sessions")
                .instanceId("local-redis")
                .database(0)
                .pattern("session:*")
                .excludePattern("session:*:expired")
                .type(RedisDataType.STRING)
                .columns(List.of("key", "type", "ttl", "size"))
                .build();

        SavedView secondView = SavedView.builder()
                .id("all-keys-22222222")
                .name("All Keys")
                .instanceId("local-redis")
                .database(2)
                .pattern("*")
                .excludePattern(null)
                .type(null)
                .columns(List.of("key", "ttl"))
                .build();

        StepVerifier.create(repository.saveIfUnderLimit(firstView, DEFAULT_TEST_LIMIT))
                .expectNext(true)
                .verifyComplete();

        StepVerifier.create(repository.saveIfUnderLimit(secondView, DEFAULT_TEST_LIMIT))
                .expectNext(true)
                .verifyComplete();

        StepVerifier.create(repository.findAll().collectList())
                .assertNext(views -> Assertions.assertThat(views)
                        .usingRecursiveComparison()
                        .isEqualTo(List.of(firstView, secondView)))
                .verifyComplete();

        StepVerifier.create(repository.deleteById("active-sessions-11111111"))
                .expectNext(true)
                .verifyComplete();

        StepVerifier.create(repository.deleteById("non-existent"))
                .expectNext(false)
                .verifyComplete();

        StepVerifier.create(repository.findAll().collectList())
                .assertNext(views -> Assertions.assertThat(views)
                        .usingRecursiveComparison()
                        .isEqualTo(List.of(secondView)))
                .verifyComplete();
    }

    @Test
    void givenConcurrentSaveRequestsAboveLimit_whenSaveIfUnderLimit_thenNeverExceedsMaxViews() {
        for (int round = 0; round < CONCURRENT_ROUNDS; round++) {
            databaseClient.sql("DROP TABLE IF EXISTS saved_views").then().block();
            R2dbcSavedViewRepository freshRepository = new R2dbcSavedViewRepository(databaseClient);
            int currentRound = round;
            List<Boolean> results = Flux.range(0, CONCURRENT_ATTEMPTS)
                    .flatMap(index -> freshRepository.saveIfUnderLimit(
                                    SavedView.builder()
                                            .id("concurrent-" + currentRound + "-" + index)
                                            .name("Concurrent " + currentRound + "-" + index)
                                            .instanceId("local-redis")
                                            .database(0)
                                            .pattern("*")
                                            .excludePattern(null)
                                            .type(null)
                                            .columns(List.of("key", "ttl"))
                                            .build(),
                                    SMALL_TEST_LIMIT)
                            .subscribeOn(Schedulers.parallel()))
                    .collectList()
                    .block();

            Assertions.assertThat(results).isNotNull();
            Assertions.assertThat(results.stream().filter(Boolean.TRUE::equals).count()).isEqualTo(SMALL_TEST_LIMIT);
            Assertions.assertThat(freshRepository.findAll().collectList().block()).hasSize((int) SMALL_TEST_LIMIT);
        }
    }

    @Test
    void givenTransientSchemaFailureTimeoutOrEdgeCaseRowValues_whenFindAllOrParseRow_thenDegradesCleanlyAndParsesDefaults() {
        DatabaseClient failingClient = Mockito.mock(DatabaseClient.class);
        DatabaseClient.GenericExecuteSpec failingSpec = Mockito.mock(DatabaseClient.GenericExecuteSpec.class);
        Mockito.doReturn(failingSpec).when(failingClient).sql(Mockito.anyString());
        Mockito.doReturn(Mono.error(new DataAccessResourceFailureException("Disk full")))
                .when(failingSpec)
                .then();

        R2dbcSavedViewRepository failingRepo = new R2dbcSavedViewRepository(failingClient);
        StepVerifier.create(failingRepo.findAll())
                .verifyComplete();
        StepVerifier.create(failingRepo.deleteById("any-id"))
                .expectError(DataAccessResourceFailureException.class)
                .verify();

        Mockito.doReturn(Mono.never()).when(failingSpec).then();
        StepVerifier.withVirtualTime(failingRepo::findAll)
                .thenAwait(R2dbcSavedViewRepository.STORAGE_TIMEOUT)
                .verifyComplete();

        Assertions.assertThatThrownBy(() -> R2dbcSavedViewRepository.loadSchemaSql("missing-schema.sql"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to load SQL schema from missing-schema.sql");

        Row rowWithNullDb = Mockito.mock(Row.class);
        Mockito.doReturn("v1").when(rowWithNullDb).get("id", String.class);
        Mockito.doReturn("View 1").when(rowWithNullDb).get("name", String.class);
        Mockito.doReturn("local-redis").when(rowWithNullDb).get("instance_id", String.class);
        Mockito.doReturn(null).when(rowWithNullDb).get("database_index", Integer.class);
        Mockito.doReturn("*").when(rowWithNullDb).get("pattern", String.class);
        Mockito.doReturn(null).when(rowWithNullDb).get("exclude_pattern", String.class);
        Mockito.doReturn(null).when(rowWithNullDb).get("key_type", String.class);
        Mockito.doReturn(StringUtils.EMPTY).when(rowWithNullDb).get("columns_csv", String.class);

        SavedView mapped = R2dbcSavedViewRepository.mapRowToSavedView(rowWithNullDb);
        Assertions.assertThat(mapped.database()).isEqualTo(CreateSavedViewCommand.DEFAULT_DATABASE);
        Assertions.assertThat(mapped.columns()).isEqualTo(CreateSavedViewCommand.DEFAULT_COLUMNS);
        Assertions.assertThat(R2dbcSavedViewRepository.parseColumnsCsv(" , , "))
                .isEqualTo(CreateSavedViewCommand.DEFAULT_COLUMNS);
    }
}
