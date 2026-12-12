package io.github.mcakardev.rediboard.client;

import io.github.mcakardev.rediboard.config.RedisConfig;
import io.github.mcakardev.rediboard.exception.KeyAlreadyExistsException;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationCommand;
import io.github.mcakardev.rediboard.model.domain.BulkKeyOperationResult;
import io.github.mcakardev.rediboard.model.domain.CliCommandCatalog;
import io.github.mcakardev.rediboard.model.domain.CliResultValue;
import io.github.mcakardev.rediboard.model.domain.CollectionMutationResult;
import io.github.mcakardev.rediboard.model.domain.ConnectionTarget;
import io.github.mcakardev.rediboard.model.domain.HashFieldDeleteCommand;
import io.github.mcakardev.rediboard.model.domain.HashFieldWriteCommand;
import io.github.mcakardev.rediboard.model.domain.InstanceConnectionProbe;
import io.github.mcakardev.rediboard.model.domain.KeyDetailQuery;
import io.github.mcakardev.rediboard.model.domain.KeyScanPage;
import io.github.mcakardev.rediboard.model.domain.KeyScanQuery;
import io.github.mcakardev.rediboard.model.domain.RedisKeySummary;
import io.github.mcakardev.rediboard.model.domain.ListElementRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementSetCommand;
import io.github.mcakardev.rediboard.model.domain.ListElementsPushCommand;
import io.github.mcakardev.rediboard.model.domain.RedisHashKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisInstanceInfo;
import io.github.mcakardev.rediboard.model.domain.RedisListKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisMetricsSnapshot;
import io.github.mcakardev.rediboard.model.domain.RedisSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisStreamKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisStringKeyDetail;
import io.github.mcakardev.rediboard.model.domain.RedisZSetKeyDetail;
import io.github.mcakardev.rediboard.model.domain.SetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.SetMembersWriteCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryCreatedResult;
import io.github.mcakardev.rediboard.model.domain.StreamEntryRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.StreamEntryWriteCommand;
import io.github.mcakardev.rediboard.model.domain.StringKeyWriteCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberRemoveCommand;
import io.github.mcakardev.rediboard.model.domain.ZSetMemberWriteCommand;
import io.github.mcakardev.rediboard.model.enums.BulkOperationType;
import io.github.mcakardev.rediboard.model.enums.ConnectionStatus;
import io.github.mcakardev.rediboard.model.enums.ListPushPosition;
import io.github.mcakardev.rediboard.model.enums.RedisDataType;
import io.github.mcakardev.rediboard.model.enums.RedisInfoSection;
import io.github.mcakardev.rediboard.model.enums.RedisMode;
import io.github.mcakardev.rediboard.service.support.RedisInfoParser;
import io.github.mcakardev.rediboard.util.CliCommandTokenizer;
import io.lettuce.core.RedisClient;
import io.lettuce.core.resource.ClientResources;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import reactor.test.StepVerifier;

@Testcontainers
class RedisClientsIntegrationTest {

    private static final int REDIS_PORT = 6379;
    private static final int SCAN_COUNT = 50;
    private static final long TEST_TTL_SECONDS = 120L;
    private static final long TEST_SHORT_TTL_SECONDS = 60L;
    private static final long BULK_TTL_SECONDS = 90L;
    private static final Duration TEST_TIMEOUT = Duration.ofSeconds(10);
    private static final String REDIS_IMAGE = "redis:7-alpine";
    private static final String INSTANCE_NAME = "Testcontainers Redis 7";
    private static final String INSTANCE_ID = "tc-redis-7";
    private static final String STRING_ALPHA_KEY = "it:str:alpha";
    private static final String STRING_BETA_KEY = "it:str:beta";
    private static final String STRING_IGNORE_KEY = "it:str:ignore";
    private static final String HASH_KEY = "it:hash";
    private static final String SET_KEY = "it:set";
    private static final String LIST_KEY = "it:list";
    private static final String ZSET_KEY = "it:zset";
    private static final String STREAM_KEY = "it:stream";
    private static final String ZERO_CURSOR = "0";
    private static final String ALL_MATCH = "*";

    @Container
    private static final GenericContainer<?> REDIS =
            new GenericContainer<>(DockerImageName.parse(REDIS_IMAGE)).withExposedPorts(REDIS_PORT);

    private static ClientResources clientResources;
    private static RedisClient redisClient;
    private static RedisConnectionManager connectionManager;
    private static LettuceReactiveRedisInstanceClient instanceClient;
    private static LettuceReactiveRedisKeyClient keyClient;
    private static LettuceReactiveRedisHashClient hashClient;
    private static LettuceReactiveRedisSetClient setClient;
    private static LettuceReactiveRedisListClient listClient;
    private static LettuceReactiveRedisZSetClient zSetClient;
    private static LettuceReactiveRedisStreamClient streamClient;
    private static LettuceReactiveRedisMonitorClient monitorClient;
    private static LettuceReactiveRedisCliClient cliClient;
    private static RedisInfoParser infoParser;
    private static ConnectionTarget target;

    @BeforeAll
    static void setUpAll() {
        RedisConfig config = new RedisConfig();
        clientResources = config.clientResources();
        redisClient = config.redisClient(clientResources);
        LettuceRedisClientFactory clientFactory = new LettuceRedisClientFactory(redisClient);
        connectionManager = new RedisConnectionManager(clientFactory);
        instanceClient = new LettuceReactiveRedisInstanceClient(connectionManager);
        keyClient = new LettuceReactiveRedisKeyClient(connectionManager);
        hashClient = new LettuceReactiveRedisHashClient(connectionManager);
        setClient = new LettuceReactiveRedisSetClient(connectionManager);
        listClient = new LettuceReactiveRedisListClient(connectionManager);
        zSetClient = new LettuceReactiveRedisZSetClient(connectionManager);
        streamClient = new LettuceReactiveRedisStreamClient(connectionManager);
        monitorClient = new LettuceReactiveRedisMonitorClient(connectionManager);
        cliClient = new LettuceReactiveRedisCliClient(connectionManager);
        infoParser = new RedisInfoParser();
        target = new ConnectionTarget(
                INSTANCE_NAME,
                REDIS.getHost(),
                REDIS.getMappedPort(REDIS_PORT),
                null,
                StringUtils.EMPTY,
                0,
                false);
    }

    @AfterAll
    static void tearDownAll() {
        if (connectionManager != null) {
            connectionManager.shutdown();
        }
        if (redisClient != null) {
            redisClient.shutdown();
        }
        if (clientResources != null) {
            clientResources.shutdown();
        }
    }

    @BeforeEach
    void flushRedis() {
        StepVerifier.create(
                        connectionManager
                                .getConnection(target)
                                .flatMap(commands -> commands.flushall()))
                .expectNext("OK")
                .verifyComplete();
    }

    @Test
    void givenRunningRedis7_whenProbeAndCheckStatus_thenReturnsConnectedAndRealMetadata() {
        ConnectionStatus status = instanceClient.checkStatus(target).block(TEST_TIMEOUT);
        InstanceConnectionProbe probe = instanceClient.probeConnection(target).block(TEST_TIMEOUT);

        Assertions.assertThat(status).isEqualTo(ConnectionStatus.CONNECTED);
        Assertions.assertThat(probe).isNotNull();
        Assertions.assertThat(probe.latencyMs()).isGreaterThanOrEqualTo(0L);
        Assertions.assertThat(probe.databases()).isGreaterThanOrEqualTo(16);

        Map<String, String> fields = infoParser.parseFields(probe.serverInfo());
        Assertions.assertThat(fields.get(RedisInfoParser.REDIS_VERSION_KEY)).startsWith("7.");
        Assertions.assertThat(infoParser.parseRedisMode(fields.get(RedisInfoParser.REDIS_MODE_KEY)))
                .isEqualTo(RedisMode.STANDALONE);
    }

    @Test
    void givenRunningRedis7_whenStringKeyCrudAndScan_thenEnforcesSetNxKeepTtlAndExactLookup() {
        RedisStringKeyDetail created = keyClient
                .setStringKey(target, new StringKeyWriteCommand(STRING_ALPHA_KEY, "v1", TEST_TTL_SECONDS))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(created).isNotNull();
        Assertions.assertThat(created.value()).isEqualTo("v1");
        Assertions.assertThat(created.ttl()).isGreaterThan(0L);

        StepVerifier.create(keyClient.setStringKey(target, new StringKeyWriteCommand(STRING_ALPHA_KEY, "dup", null)))
                .expectError(KeyAlreadyExistsException.class)
                .verify();

        RedisStringKeyDetail keptTtl = keyClient
                .updateStringKey(target, new StringKeyWriteCommand(STRING_ALPHA_KEY, "v2", null))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(keptTtl).isNotNull();
        Assertions.assertThat(keptTtl.value()).isEqualTo("v2");
        Assertions.assertThat(keptTtl.ttl()).isGreaterThan(0L);

        RedisStringKeyDetail clearedTtl = keyClient
                .updateStringKey(
                        target,
                        new StringKeyWriteCommand(
                                STRING_ALPHA_KEY, "v3", StringKeyWriteCommand.PERSISTENT_TTL))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(clearedTtl).isNotNull();
        Assertions.assertThat(clearedTtl.ttl()).isEqualTo(-1L);

        keyClient
                .setStringKey(target, new StringKeyWriteCommand(STRING_BETA_KEY, "b", TEST_SHORT_TTL_SECONDS))
                .block(TEST_TIMEOUT);
        keyClient
                .setStringKey(target, new StringKeyWriteCommand(STRING_IGNORE_KEY, "c", TEST_SHORT_TTL_SECONDS))
                .block(TEST_TIMEOUT);

        KeyScanPage exactPage = keyClient
                .scanKeys(target, new KeyScanQuery(STRING_ALPHA_KEY, null, null, ZERO_CURSOR, SCAN_COUNT))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(exactPage).isNotNull();
        Assertions.assertThat(exactPage.keys()).hasSize(1);
        Assertions.assertThat(exactPage.keys().get(0).key()).isEqualTo(STRING_ALPHA_KEY);

        KeyScanPage wildcardPage = keyClient
                .scanKeys(
                        target,
                        new KeyScanQuery("it:str:*", "*ignore*", RedisDataType.STRING, ZERO_CURSOR, SCAN_COUNT))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(wildcardPage).isNotNull();
        Assertions.assertThat(wildcardPage.keys())
                .extracting(RedisKeySummary::key)
                .containsExactlyInAnyOrder(STRING_ALPHA_KEY, STRING_BETA_KEY);

        BulkKeyOperationResult bulkSetTtl = keyClient
                .executeBulkOperation(
                        target,
                        new BulkKeyOperationCommand(
                                BulkOperationType.SET_TTL,
                                List.of(STRING_ALPHA_KEY, STRING_BETA_KEY),
                                BULK_TTL_SECONDS))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(bulkSetTtl).isNotNull();
        Assertions.assertThat(bulkSetTtl.affectedCount()).isEqualTo(2L);

        Boolean deleted = keyClient.deleteKey(target, STRING_ALPHA_KEY).block(TEST_TIMEOUT);
        Assertions.assertThat(deleted).isTrue();
    }

    @Test
    void givenRunningRedis7_whenCollectionAndStreamOperations_thenRoundTripsHashSetListZSetAndStream() {
        connectionManager
                .getConnection(target)
                .flatMap(commands -> commands.hset(HASH_KEY, "seed", "1")
                        .then(commands.sadd(SET_KEY, "seed"))
                        .then(commands.rpush(LIST_KEY, "a"))
                        .then(commands.zadd(ZSET_KEY, 1.0, "seed"))
                        .then(commands.xadd(STREAM_KEY, Map.of("seed", "1"))))
                .block(TEST_TIMEOUT);

        CollectionMutationResult hashUpsert = hashClient
                .upsertField(target, new HashFieldWriteCommand(HASH_KEY, "name", "alice"))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(hashUpsert).isNotNull();
        Assertions.assertThat(hashUpsert.affectedCount()).isEqualTo(1L);
        RedisHashKeyDetail hashDetail = hashClient
                .getHashKey(target, KeyDetailQuery.of(HASH_KEY, false, ZERO_CURSOR, SCAN_COUNT, ALL_MATCH))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(hashDetail).isNotNull();
        Assertions.assertThat(hashDetail.value()).containsEntry("name", "alice");
        hashClient.deleteField(target, new HashFieldDeleteCommand(HASH_KEY, "name")).block(TEST_TIMEOUT);

        CollectionMutationResult setAdd = setClient
                .addMembers(target, new SetMembersWriteCommand(SET_KEY, List.of("m1", "m2")))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(setAdd).isNotNull();
        Assertions.assertThat(setAdd.affectedCount()).isEqualTo(2L);
        RedisSetKeyDetail setDetail = setClient
                .getSetKey(target, KeyDetailQuery.of(SET_KEY, false, ZERO_CURSOR, SCAN_COUNT, ALL_MATCH))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(setDetail).isNotNull();
        Assertions.assertThat(setDetail.value()).contains("seed", "m1", "m2");
        setClient.removeMember(target, new SetMemberRemoveCommand(SET_KEY, "m1")).block(TEST_TIMEOUT);

        listClient
                .pushElements(target, new ListElementsPushCommand(LIST_KEY, ListPushPosition.TAIL, List.of("b")))
                .block(TEST_TIMEOUT);
        listClient
                .setElementAtIndex(target, new ListElementSetCommand(LIST_KEY, 1L, "b-updated"))
                .block(TEST_TIMEOUT);
        RedisListKeyDetail listDetail = listClient
                .getListKey(target, KeyDetailQuery.of(LIST_KEY, false, ZERO_CURSOR, SCAN_COUNT, ALL_MATCH, 0L, SCAN_COUNT))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(listDetail).isNotNull();
        Assertions.assertThat(listDetail.value()).containsExactly("a", "b-updated");
        listClient.removeElements(target, new ListElementRemoveCommand(LIST_KEY, "a", 1L)).block(TEST_TIMEOUT);

        zSetClient.upsertMember(target, new ZSetMemberWriteCommand(ZSET_KEY, "player1", 42.5)).block(TEST_TIMEOUT);
        RedisZSetKeyDetail zSetDetail = zSetClient
                .getZSetKey(target, KeyDetailQuery.of(ZSET_KEY, false, ZERO_CURSOR, SCAN_COUNT, ALL_MATCH))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(zSetDetail).isNotNull();
        Assertions.assertThat(zSetDetail.value())
                .anySatisfy(scored -> {
                    Assertions.assertThat(scored.member()).isEqualTo("player1");
                    Assertions.assertThat(scored.score()).isEqualTo(42.5);
                });
        zSetClient.removeMember(target, new ZSetMemberRemoveCommand(ZSET_KEY, "player1")).block(TEST_TIMEOUT);

        StreamEntryCreatedResult streamCreated = streamClient
                .addEntry(target, new StreamEntryWriteCommand(STREAM_KEY, "*", Map.of("event", "login")))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(streamCreated).isNotNull();
        RedisStreamKeyDetail streamDetail = streamClient
                .getStreamKey(
                        target,
                        KeyDetailQuery.of(STREAM_KEY, false, ZERO_CURSOR, SCAN_COUNT, ALL_MATCH, 0L, SCAN_COUNT, "-", "+"))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(streamDetail).isNotNull();
        Assertions.assertThat(streamDetail.value()).hasSize(2);
        Assertions.assertThat(streamDetail.value().get(1).fields()).containsEntry("event", "login");
        streamClient
                .deleteEntry(target, new StreamEntryRemoveCommand(STREAM_KEY, streamCreated.entryId()))
                .block(TEST_TIMEOUT);
    }

    @Test
    void givenRunningRedis7_whenFetchInfo_thenParsesRealRedisMetricsAndInstanceInfo() {
        keyClient.setStringKey(target, new StringKeyWriteCommand("it:info:key", "1", null)).block(TEST_TIMEOUT);

        String rawInfo = monitorClient.fetchInfo(target, RedisInfoSection.ALL).block(TEST_TIMEOUT);
        Assertions.assertThat(rawInfo).isNotBlank();

        Instant now = Instant.now();
        RedisInstanceInfo instanceInfo = infoParser.parseInstanceInfo(INSTANCE_ID, rawInfo, now);
        RedisMetricsSnapshot snapshot = infoParser.parseMetricsSnapshot(rawInfo, now);

        Assertions.assertThat(instanceInfo.version()).startsWith("7.");
        Assertions.assertThat(instanceInfo.totalKeys()).isGreaterThanOrEqualTo(1L);
        Assertions.assertThat(snapshot.usedMemory()).isGreaterThan(0L);
        Assertions.assertThat(snapshot.totalKeys()).isGreaterThanOrEqualTo(1L);
    }

    @Test
    void givenRunningRedis7_whenExecuteCliCommandsOverResp3_thenDecodesTypesAndDiscoversReadOnlyCatalog() {
        CliCommandCatalog catalog = cliClient.getReadOnlyCommands(target).block(TEST_TIMEOUT);
        Assertions.assertThat(catalog).isNotNull();
        Assertions.assertThat(catalog.degraded()).isFalse();
        Assertions.assertThat(catalog.readOnlyCommands()).contains("GET", "PING", "MEMORY USAGE");

        CliResultValue pingResult = cliClient
                .executeCommand(target, CliCommandTokenizer.parse("PING", false))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(pingResult).isEqualTo(CliResultValue.ofString("PONG"));

        cliClient
                .executeCommand(target, CliCommandTokenizer.parse("SET it:cli:k hello", false))
                .block(TEST_TIMEOUT);
        CliResultValue getResult = cliClient
                .executeCommand(target, CliCommandTokenizer.parse("GET it:cli:k", false))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(getResult).isEqualTo(CliResultValue.ofString("hello"));

        CliResultValue nilResult = cliClient
                .executeCommand(target, CliCommandTokenizer.parse("GET it:cli:missing", false))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(nilResult).isEqualTo(CliResultValue.ofNil());

        CliResultValue incrResult = cliClient
                .executeCommand(target, CliCommandTokenizer.parse("INCR it:cli:counter", false))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(incrResult).isEqualTo(CliResultValue.ofInteger(1L));

        cliClient
                .executeCommand(target, CliCommandTokenizer.parse("ZADD it:cli:z 12.5 m1", false))
                .block(TEST_TIMEOUT);
        CliResultValue zscoreResult = cliClient
                .executeCommand(target, CliCommandTokenizer.parse("ZSCORE it:cli:z m1", false))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(zscoreResult)
                .asInstanceOf(InstanceOfAssertFactories.type(CliResultValue.CliDouble.class))
                .extracting(CliResultValue.CliDouble::value)
                .isEqualTo(12.5);

        cliClient
                .executeCommand(target, CliCommandTokenizer.parse("HSET it:cli:h f1 v1", false))
                .block(TEST_TIMEOUT);
        CliResultValue hgetallResult = cliClient
                .executeCommand(target, CliCommandTokenizer.parse("HGETALL it:cli:h", false))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(hgetallResult)
                .asInstanceOf(InstanceOfAssertFactories.type(CliResultValue.CliArray.class))
                .extracting(CliResultValue.CliArray::elements)
                .isEqualTo(List.of(CliResultValue.ofString("f1"), CliResultValue.ofString("v1")));

        cliClient
                .executeCommand(target, CliCommandTokenizer.parse("SADD it:cli:s s1", false))
                .block(TEST_TIMEOUT);
        CliResultValue smembersResult = cliClient
                .executeCommand(target, CliCommandTokenizer.parse("SMEMBERS it:cli:s", false))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(smembersResult)
                .asInstanceOf(InstanceOfAssertFactories.type(CliResultValue.CliArray.class))
                .extracting(CliResultValue.CliArray::elements)
                .isEqualTo(List.of(CliResultValue.ofString("s1")));

        CliResultValue errorResult = cliClient
                .executeCommand(target, CliCommandTokenizer.parse("NO_SUCH_COMMAND", false))
                .block(TEST_TIMEOUT);
        Assertions.assertThat(errorResult).isInstanceOf(CliResultValue.CliError.class);
    }
}
