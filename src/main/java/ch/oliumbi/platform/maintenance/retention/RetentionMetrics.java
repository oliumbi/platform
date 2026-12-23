package ch.oliumbi.platform.maintenance.retention;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/**
 * Retention freshness and failure meters for Prometheus. The timestamp gauge
 * mirrors the backup freshness pattern: zero/absent or older than the weekly
 * schedule allows means no successful run is on record.
 */
@Component
public class RetentionMetrics {

    private final AtomicLong lastSuccessEpochSeconds = new AtomicLong();
    private final Counter failures;

    public RetentionMetrics(MeterRegistry registry) {
        Gauge.builder("platform_retention_last_success_timestamp_seconds", lastSuccessEpochSeconds, AtomicLong::get)
                .description("Epoch seconds of the last successful retention run (0 means never)")
                .register(registry);
        failures = Counter.builder("platform_retention_failures")
                .description("Scheduled retention runs that failed")
                .register(registry);
    }

    public void recordSuccess(Instant at) {
        lastSuccessEpochSeconds.set(at.getEpochSecond());
    }

    public void recordFailure() {
        failures.increment();
    }
}
