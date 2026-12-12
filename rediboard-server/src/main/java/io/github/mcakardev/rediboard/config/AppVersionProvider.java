package io.github.mcakardev.rediboard.config;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AppVersionProvider {

    public static final String FALLBACK_VERSION = "dev";

    private final ObjectProvider<BuildProperties> buildPropertiesProvider;

    public String getVersion() {
        BuildProperties buildProperties = buildPropertiesProvider.getIfAvailable();
        if (buildProperties == null || StringUtils.isBlank(buildProperties.getVersion())) {
            return FALLBACK_VERSION;
        }
        return buildProperties.getVersion().trim();
    }
}
