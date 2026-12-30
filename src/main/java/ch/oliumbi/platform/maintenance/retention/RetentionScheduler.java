package ch.oliumbi.platform.maintenance.retention;

import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(prefix = "platform.retention", name = "enabled", havingValue = "true")
public class RetentionScheduler {

    private static final Logger log = LoggerFactory.getLogger(RetentionScheduler.class);

    private final RetentionService retention;
    private final RetentionMetrics metrics;

    public RetentionScheduler(RetentionService retention, RetentionMetrics metrics) {
        this.retention = retention;
        this.metrics = metrics;
    }

    @Scheduled(cron = "${platform.retention.cron:0 0 4 * * SUN}")
    public void run() {
        try {
            retention.run();
            // Recorded only after the service returns: a transaction rollback or
            // failed run never advances the success timestamp.
            metrics.recordSuccess(Instant.now());
        } catch (RuntimeException exception) {
            metrics.recordFailure();
            log.error("Scheduled retention run failed", exception);
        }
    }

    // Legacy identity purged expired sessions hourly; keep that cadence
    // independent of the weekly cross-schema retention sweep.
    @Scheduled(cron = "0 0 * * * *")
    public void purgeSessions() {
        try {
            retention.purgeSessions();
        } catch (RuntimeException exception) {
            log.error("Scheduled session purge failed", exception);
        }
    }
}
