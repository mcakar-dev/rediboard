package io.github.mcakardev.rediboard.config;

import java.util.Properties;
import org.apache.commons.lang3.StringUtils;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;

@ExtendWith(MockitoExtension.class)
class AppVersionProviderTest {

    private static final String VERSION_PROPERTY = "version";

    @Mock
    private ObjectProvider<BuildProperties> buildPropertiesProvider;

    @Test
    void givenBuildPropertiesWithVersion_whenGetVersion_thenReturnsTrimmedVersion() {
        Properties props = new Properties();
        props.setProperty(VERSION_PROPERTY, " 0.1.1 ");
        Mockito.doReturn(new BuildProperties(props)).when(buildPropertiesProvider).getIfAvailable();

        AppVersionProvider provider = new AppVersionProvider(buildPropertiesProvider);

        Assertions.assertThat(provider.getVersion()).isEqualTo("0.1.1");
    }

    @Test
    void givenMissingBuildProperties_whenGetVersion_thenReturnsFallbackDev() {
        Mockito.doReturn(null).when(buildPropertiesProvider).getIfAvailable();

        AppVersionProvider provider = new AppVersionProvider(buildPropertiesProvider);

        Assertions.assertThat(provider.getVersion()).isEqualTo(AppVersionProvider.FALLBACK_VERSION);
    }

    @Test
    void givenBlankBuildPropertiesVersion_whenGetVersion_thenReturnsFallbackDev() {
        Properties props = new Properties();
        props.setProperty(VERSION_PROPERTY, StringUtils.SPACE);
        Mockito.doReturn(new BuildProperties(props)).when(buildPropertiesProvider).getIfAvailable();

        AppVersionProvider provider = new AppVersionProvider(buildPropertiesProvider);

        Assertions.assertThat(provider.getVersion()).isEqualTo(AppVersionProvider.FALLBACK_VERSION);
    }
}
