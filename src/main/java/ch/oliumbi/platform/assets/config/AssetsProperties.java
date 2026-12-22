package ch.oliumbi.platform.assets.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("assets")
public record AssetsProperties(
        @NotNull @DefaultValue("./media") Path storageRoot,
        @Min(1) @DefaultValue("52428800") long documentMaxBytes,
        @Min(1) @DefaultValue("24") long cleanupGraceHours,
        @Min(1) @DefaultValue("3600000") long cleanupDelayMs) {
}
