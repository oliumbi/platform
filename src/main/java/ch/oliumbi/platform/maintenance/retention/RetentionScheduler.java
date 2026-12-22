package ch.oliumbi.platform.maintenance.retention;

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

    public RetentionScheduler(RetentionService retention) {
        this.retention = retention;
    }

    @Scheduled(cron = "${platform.retention.cron:0 0 4 * * SUN}")
    public void run() {
        try {
            retention.run();
        } catch (RuntimeException exception) {
            log.error("Scheduled retention run failed", exception);
        }
    }
}
