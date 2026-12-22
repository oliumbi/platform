package ch.oliumbi.platform.maintenance.retention;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Retention statements intentionally stay as SQL: they span every module's
 * tables and rely on PostgreSQL interval arithmetic and referential subqueries
 * that map poorly onto per-module JPA entities.
 */
@Repository
public class RetentionCleanupRepository {

    private final JdbcTemplate jdbc;

    public RetentionCleanupRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void lock() {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtext('platform.retention'))", resultSet -> null);
    }

    public int deleteQueueMessages(int days) {
        // Queue rows go first so a terminal delivery older than the message
        // retention window still proves the queue row was processed.
        return jdbc.update("""
                DELETE FROM queue.message q
                WHERE q.created_at < now() - make_interval(days => ?)
                  AND EXISTS (
                      SELECT 1
                      FROM messaging.message m
                      WHERE m.queue_id = q.id
                        AND m.status IN ('SENT', 'FAILED')
                  )
                """, days);
    }

    public int deleteMessages(int days) {
        return jdbc.update("""
                DELETE FROM messaging.message
                WHERE status IN ('SENT', 'FAILED')
                  AND created_at < now() - make_interval(days => ?)
                """, days);
    }

    public int deleteSessions(int days) {
        // Matches the legacy identity SessionPurgeService rule: expired sessions
        // (revoked or not) are removed once they are past expiresAt + retention.
        return jdbc.update("""
                DELETE FROM identity.account_session
                WHERE expires_at < now() - make_interval(days => ?)
                """, days);
    }

    public int deleteAuditEvents(int days) {
        return jdbc.update("""
                DELETE FROM studio.audit_event
                WHERE created_at < now() - make_interval(days => ?)
                """, days);
    }

    public int deleteNotifications(int days) {
        return jdbc.update("""
                DELETE FROM studio.notification
                WHERE created_at < now() - make_interval(days => ?)
                """, days);
    }

    public int deleteAnalyticsRows(int days) {
        return jdbc.update("""
                DELETE FROM analytics.view_daily
                WHERE day < current_date - make_interval(days => ?)
                """, days);
    }

    public int deletePendingSubscribers(int days) {
        return jdbc.update("""
                DELETE FROM zelglihof.subscriber
                WHERE status = 'pending'
                  AND requested_at < now() - make_interval(days => ?)
                """, days);
    }

    public int deleteUnsubscribedSubscribers(int days) {
        return jdbc.update("""
                DELETE FROM zelglihof.subscriber
                WHERE status = 'unsubscribed'
                  AND unsubscribed_at < now() - make_interval(days => ?)
                """, days);
    }

    public int deleteZelglihofInquiries(int days) {
        return jdbc.update("""
                DELETE FROM zelglihof.inquiry
                WHERE status IN ('completed', 'cancelled')
                  AND updated_at < now() - make_interval(days => ?)
                """, days);
    }

    public int deleteUncletInquiries(int days) {
        return jdbc.update("""
                DELETE FROM unclet.inquiry
                WHERE status IN ('completed', 'cancelled')
                  AND updated_at < now() - make_interval(days => ?)
                """, days);
    }

    public int deleteZelglihofReservations(int days) {
        return jdbc.update("""
                DELETE FROM zelglihof.product_reservation
                WHERE status IN ('completed', 'cancelled')
                  AND updated_at < now() - make_interval(days => ?)
                """, days);
    }

    public int deleteJublawomaDonationCommitments(int days) {
        return jdbc.update("""
                DELETE FROM jublawoma.donation_commitment c
                WHERE c.created_at < now() - make_interval(days => ?)
                  AND NOT EXISTS (
                      SELECT 1
                      FROM jublawoma.donation d
                      WHERE d.id = c.donation_id
                        AND d.ends_at > now()
                  )
                """, days);
    }
}
