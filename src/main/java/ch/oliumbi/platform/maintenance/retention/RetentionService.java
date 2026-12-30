package ch.oliumbi.platform.maintenance.retention;

import ch.oliumbi.platform.maintenance.config.RetentionProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RetentionService {

    private static final Logger log = LoggerFactory.getLogger(RetentionService.class);

    private final RetentionCleanupRepository cleanup;
    private final RetentionProperties properties;

    public RetentionService(RetentionCleanupRepository cleanup, RetentionProperties properties) {
        this.cleanup = cleanup;
        this.properties = properties;
    }

    @Transactional
    public int purgeSessions() {
        cleanup.lock();
        var deleted = cleanup.deleteSessions(properties.getDays().getSession());
        if (deleted > 0) {
            log.info("session purge deleted {} expired sessions", deleted);
        }
        return deleted;
    }

    @Transactional
    public RetentionResult run() {
        cleanup.lock();
        var days = properties.getDays();

        var result = new RetentionResult(
                cleanup.deleteQueueMessages(days.getQueue()),
                cleanup.deleteMessages(days.getMessage()),
                cleanup.deleteSessions(days.getSession()),
                cleanup.deleteAuditEvents(days.getAudit()),
                cleanup.deleteNotifications(days.getNotification()),
                cleanup.deleteAnalyticsRows(days.getAnalytics()),
                cleanup.deletePendingSubscribers(days.getPendingSubscriber()),
                cleanup.deleteUnsubscribedSubscribers(days.getUnsubscribedSubscriber()),
                cleanup.deleteZelglihofInquiries(days.getProduct()),
                cleanup.deleteUncletInquiries(days.getProduct()),
                cleanup.deleteZelglihofReservations(days.getProduct()),
                cleanup.deleteJublawomaDonationCommitments(days.getProduct()));
        log.info("retention completed {}", result);
        return result;
    }
}
