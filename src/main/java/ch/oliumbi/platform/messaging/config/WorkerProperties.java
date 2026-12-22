package ch.oliumbi.platform.messaging.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

@Validated
@ConfigurationProperties("messaging.worker")
public record WorkerProperties(
        @Min(1) @DefaultValue("10") int batchSize,
        @Min(1) @DefaultValue("1000") long acceptPollDelayMs,
        @Min(1) @DefaultValue("1000") long deliverPollDelayMs,
        @Min(1) @DefaultValue("30000") long initialDelayMs,
        @NotNull @DefaultValue("10m") Duration leaseDuration,
        @NotNull @DefaultValue("2m,4m,8m,16m") List<@NotNull Duration> retryDelays) {

    public WorkerProperties {
        if (retryDelays != null) {
            retryDelays = List.copyOf(retryDelays);
        }
    }

    @AssertTrue(message = "Lease duration and retry delays must be positive")
    public boolean isTimingValid() {
        return (leaseDuration == null || isPositive(leaseDuration))
                && (retryDelays == null || retryDelays.stream().allMatch(WorkerProperties::isPositive));
    }

    private static boolean isPositive(Duration duration) {
        return !duration.isNegative() && !duration.isZero();
    }
}
