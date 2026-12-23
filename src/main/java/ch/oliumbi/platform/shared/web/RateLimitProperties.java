package ch.oliumbi.platform.shared.web;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties("platform.rate-limit")
public record RateLimitProperties(
        boolean enabled,
        @DefaultValue("10") int loginPerMinute,
        @DefaultValue("60") int publicWritesPerMinute,
        boolean trustForwardedHeaders) {}
