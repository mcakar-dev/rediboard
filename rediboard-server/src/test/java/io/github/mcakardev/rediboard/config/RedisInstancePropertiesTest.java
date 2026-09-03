package io.github.mcakardev.rediboard.config;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.test.context.TestPropertySource;

class RedisInstancePropertiesTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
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
            RedisInstanceProperties.Instance instance = properties.instances().get("0");
            Assertions.assertThat(instance.name()).isEqualTo("Local Redis");
            Assertions.assertThat(instance.host()).isEqualTo("localhost");
            Assertions.assertThat(instance.port()).isEqualTo(6379);
            Assertions.assertThat(instance.database()).isEqualTo(1);
            Assertions.assertThat(instance.ssl()).isFalse();
            Assertions.assertThat(instance.readOnly()).isTrue();
        });
    }

    @Test
    void givenPasswordSet_whenToString_thenPasswordIsRedacted() {
        RedisInstanceProperties.Instance instance =
                new RedisInstanceProperties.Instance("Local Redis", "localhost", 6379, "super-secret", 0, false, false);

        String result = instance.toString();

        Assertions.assertThat(result).doesNotContain("super-secret").contains("<redacted>");
    }

    @Test
    void givenNoPassword_whenToString_thenIndicatesEmptyPassword() {
        RedisInstanceProperties.Instance instance =
                new RedisInstanceProperties.Instance("Local Redis", "localhost", 6379, "", 0, false, false);

        String result = instance.toString();

        Assertions.assertThat(result).contains("<empty>");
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

        @Autowired
        private RedisInstanceProperties properties;

        @Test
        void givenOnlyHostAndPortOverridden_whenBound_thenYamlDefaultsStillApplyForOtherFields() {
            RedisInstanceProperties.Instance instance = properties.instances().get("0");

            Assertions.assertThat(instance.host()).isEqualTo("override-host");
            Assertions.assertThat(instance.port()).isEqualTo(16379);
            Assertions.assertThat(instance.name()).isEqualTo("Local Redis");
        }
    }
}
