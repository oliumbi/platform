package ch.oliumbi.platform.maintenance.retention;

import ch.oliumbi.platform.maintenance.config.RetentionProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RetentionService {

    private static final Logger log = LoggerFactory.getLogger(RetentionService.class);

    private final JdbcTemplate jdbc;
    private final RetentionProperties properties;

    public RetentionService(JdbcTemplate jdbc, RetentionProperties properties) {
        this.jdbc = jdbc;
        this.properties = properties;
    }

    @Transactional
    public RetentionResult run() {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtext('platform.retention'))", resultSet -> null);
        var days = properties.getDays();

        // Queue rows go first so a terminal delivery older than the message
        // retention window still proves the queue row was processed.
        var queueMessages = jdbc.update("""
                DELETE FROM queue.message q
                WHERE q.created_at < now() - make_interval(days => ?)
                  AND EXISTS (
                      SELECT 1
                      FROM messaging.message m
                      WHERE m.queue_id = q.id
                        AND m.status IN ('SENT', 'FAILED')
                  )
                """, days.getQueue());
        var messages = jdbc.update("""
                DELETE FROM messaging.message
                WHERE status IN ('SENT', 'FAILED')
                  AND created_at < now() - make_interval(days => ?)
                """, days.getMessage());
        var auditEvents = jdbc.update("""
                DELETE FROM studio.audit_event
                WHERE created_at < now() - make_interval(days => ?)
                """, days.getAudit());
        var notifications = jdbc.update("""
                DELETE FROM studio.notification
                WHERE created_at < now() - make_interval(days => ?)
                """, days.getNotification());
        var analyticsRows = jdbc.update("""
                DELETE FROM analytics.view_daily
                WHERE day < current_date - make_interval(days => ?)
                """, days.getAnalytics());
        var pendingSubscribers = jdbc.update("""
                DELETE FROM zelglihof.subscriber
                WHERE status = 'pending'
                  AND requested_at < now() - make_interval(days => ?)
                """, days.getPendingSubscriber());
        var unsubscribedSubscribers = jdbc.update("""
                DELETE FROM zelglihof.subscriber
                WHERE status = 'unsubscribed'
                  AND unsubscribed_at < now() - make_interval(days => ?)
                """, days.getUnsubscribedSubscriber());
        var zelglihofInquiries = jdbc.update("""
                DELETE FROM zelglihof.inquiry
                WHERE status IN ('completed', 'cancelled')
                  AND updated_at < now() - make_interval(days => ?)
                """, days.getProduct());
        var uncletInquiries = jdbc.update("""
                DELETE FROM unclet.inquiry
                WHERE status IN ('completed', 'cancelled')
                  AND updated_at < now() - make_interval(days => ?)
                """, days.getProduct());
        var zelglihofReservations = jdbc.update("""
                DELETE FROM zelglihof.product_reservation
                WHERE status IN ('completed', 'cancelled')
                  AND updated_at < now() - make_interval(days => ?)
                """, days.getProduct());
        var jublawomaDonationCommitments = jdbc.update("""
                DELETE FROM jublawoma.donation_commitment c
                WHERE c.created_at < now() - make_interval(days => ?)
                  AND NOT EXISTS (
                      SELECT 1
                      FROM jublawoma.donation d
                      WHERE d.id = c.donation_id
                        AND d.ends_at > now()
                  )
                """, days.getProduct());

        var result = new RetentionResult(
                queueMessages,
                messages,
                auditEvents,
                notifications,
                analyticsRows,
                pendingSubscribers,
                unsubscribedSubscribers,
                zelglihofInquiries,
                uncletInquiries,
                zelglihofReservations,
                jublawomaDonationCommitments);
        log.info("retention completed {}", result);
        return result;
    }
}
