package ch.oliumbi.platform.assets.image;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("assets.image")
public record ImageProperties(
        @Min(1) @DefaultValue("20971520") long maxBytes,
        @Min(1) @DefaultValue("40000000") long maxPixels,
        @Min(1) @DefaultValue("12000") int maxSide,
        @Min(1) @DefaultValue("3072") int masterMaxSide,
        @Min(1) @DefaultValue("1") int concurrency) {
}
