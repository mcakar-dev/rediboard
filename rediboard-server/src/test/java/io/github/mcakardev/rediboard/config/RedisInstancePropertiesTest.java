package io.github.mcakardev.rediboard.config;

import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.validation.ValidationAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.context.TestPropertySource;

class RedisInstancePropertiesTest {

    private static final String INSTANCE_KEY_ZERO = "0";
    private static final String DEFAULT_NAME = "Local Redis";
    private static final String DEFAULT_HOST = "localhost";
    private static final String OVERRIDE_HOST = "override-host";
    private static final int DEFAULT_PORT = 6379;
    private static final int OVERRIDE_PORT = 16379;
    private static final String SECRET_PASSWORD = "super-secret";
    private static final String REDACTED_MASK = "<redacted>";
    private static final String EMPTY_MASK = "<empty>";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(TestConfig.class)
            .withPropertyValues(
                    "redis.instances.0.name=Local Redis",
                    "redis.instances.0.host=localhost",
                    "redis.instances.0.port=6379",
                    "redis.instances.0.database=1",
                    "redis.instances.0.ssl=false",
                    "redis.instances.0.readOnly=true");

    @Test
    void givenYamlProperties_whenBound_thenInstanceFieldsMatchConfiguration() {
        contextRunner.run(context -> {
            RedisInstanceProperties properties = context.getBean(RedisInstanceProperties.class);

            Assertions.assertThat(properties.instances()).hasSize(1);
            RedisInstanceProperties.Instance instance = properties.instances().get(INSTANCE_KEY_ZERO);
            Assertions.assertThat(instance.name()).isEqualTo(DEFAULT_NAME);
            Assertions.assertThat(instance.host()).isEqualTo(DEFAULT_HOST);
            Assertions.assertThat(instance.port()).isEqualTo(DEFAULT_PORT);
            Assertions.assertThat(instance.database()).isEqualTo(1);
            Assertions.assertThat(instance.ssl()).isFalse();
            Assertions.assertThat(instance.readOnly()).isTrue();
        });
    }

    @Test
    void givenPasswordSet_whenToString_thenPasswordIsRedacted() {
        RedisInstanceProperties.Instance instance = new RedisInstanceProperties.Instance(
                DEFAULT_NAME, DEFAULT_HOST, DEFAULT_PORT, null, SECRET_PASSWORD, 0, false, false);

        String result = instance.toString();

        Assertions.assertThat(result).doesNotContain(SECRET_PASSWORD).contains(REDACTED_MASK);
    }

    @Test
    void givenNoPassword_whenToString_thenIndicatesEmptyPassword() {
        RedisInstanceProperties.Instance instance = new RedisInstanceProperties.Instance(
                DEFAULT_NAME, DEFAULT_HOST, DEFAULT_PORT, null, StringUtils.EMPTY, 0, false, false);

        String result = instance.toString();

        Assertions.assertThat(result).contains(EMPTY_MASK);
    }

    @Test
    void givenCredentialsAndSsl_whenIdentityKeyAndToConnectionTarget_thenMappedCleanly() {
        RedisInstanceProperties.Instance plain =
                new RedisInstanceProperties.Instance("Plain", DEFAULT_HOST, DEFAULT_PORT, null, null, 2, false, false);
        RedisInstanceProperties.Instance secured = new RedisInstanceProperties.Instance(
                "Secured", DEFAULT_HOST, DEFAULT_PORT, "admin", "secret", 2, true, false);

        Assertions.assertThat(plain.identityKey()).isEqualTo("localhost:6379/2");
        Assertions.assertThat(secured.identityKey()).isEqualTo(plain.identityKey()).doesNotContain("secret");
        Assertions.assertThat(secured.toConnectionTarget().host()).isEqualTo(DEFAULT_HOST);
        Assertions.assertThat(secured.toConnectionTarget().username()).isEqualTo("admin");
        Assertions.assertThat(secured.toConnectionTarget().ssl()).isTrue();
        Assertions.assertThat(secured.toConnectionTarget(7).database()).isEqualTo(7);
        Assertions.assertThat(secured.toConnectionTarget(7).identityKey()).isEqualTo("localhost:6379/7");
    }

    @Test
    void givenInvalidInstanceConfiguration_whenStartupContextBinds_thenFailsValidation() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues(
                        "redis.instances.0.name=Local Redis",
                        "redis.instances.0.host=localhost",
                        "redis.instances.0.port=70000")
                .run(context -> Assertions.assertThat(context).hasFailed());

        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withUserConfiguration(TestConfig.class)
                .withPropertyValues(
                        "redis.instances.0.name=Local Redis",
                        "redis.instances.0.host=  ",
                        "redis.instances.0.port=6379")
                .run(context -> Assertions.assertThat(context).hasFailed());

        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
                .withUserConfiguration(TestConfig.class)
                .run(context -> Assertions.assertThat(context).hasFailed());
    }

    @EnableConfigurationProperties(RedisInstanceProperties.class)
    static class TestConfig {}

    @Nested
    @SpringBootTest
    @TestPropertySource(
            properties = {
                "spring.r2dbc.url=r2dbc:h2:mem:///partialoverride;DB_CLOSE_DELAY=-1",
                "redis.instances.0.host=override-host",
                "redis.instances.0.port=16379"
            })
    class PartialEnvironmentOverrideTest {

        private final RedisInstanceProperties properties;

        @Autowired
        PartialEnvironmentOverrideTest(RedisInstanceProperties properties) {
            this.properties = properties;
        }

        @Test
        void givenOnlyHostAndPortOverridden_whenBound_thenYamlDefaultsStillApplyForOtherFields() {
            RedisInstanceProperties.Instance instance = properties.instances().get(INSTANCE_KEY_ZERO);

            Assertions.assertThat(instance.host()).isEqualTo(OVERRIDE_HOST);
            Assertions.assertThat(instance.port()).isEqualTo(OVERRIDE_PORT);
            Assertions.assertThat(instance.name()).isEqualTo(DEFAULT_NAME);
        }
    }
}
