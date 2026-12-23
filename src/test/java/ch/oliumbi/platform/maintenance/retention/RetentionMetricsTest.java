package ch.oliumbi.platform.maintenance.retention;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class RetentionMetricsTest {

    @Test
    void exposesFreshnessAndFailureCounters() {
        var registry = new SimpleMeterRegistry();
        var metrics = new RetentionMetrics(registry);

        var gauge = registry.get("platform_retention_last_success_timestamp_seconds")
                .gauge();
        assertThat(gauge.value()).isZero();

        metrics.recordSuccess(Instant.ofEpochSecond(1_700_000_000L));
        assertThat(gauge.value()).isEqualTo(1_700_000_000d);

        metrics.recordFailure();
        metrics.recordFailure();
        assertThat(registry.get("platform_retention_failures").counter().count())
                .isEqualTo(2d);
    }
}
