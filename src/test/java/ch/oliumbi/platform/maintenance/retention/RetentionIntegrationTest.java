package ch.oliumbi.platform.maintenance.retention;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(properties = {"messaging.worker.initial-delay-ms=3600000"})
@EnabledIfEnvironmentVariable(named = "PLATFORM_TEST_JDBC_URL", matches = ".+")
class RetentionIntegrationTest {

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("PLATFORM_TEST_JDBC_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("PLATFORM_TEST_DATABASE_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("PLATFORM_TEST_DATABASE_PASSWORD"));
    }

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private RetentionService retention;

    @Autowired
    private ApplicationContext context;

    @BeforeEach
    void clean() {
        jdbc.update("""
                DELETE FROM messaging.message_attempt
                WHERE message_id IN (SELECT id FROM messaging.message WHERE recipient LIKE 'retention-test%')
                """);
        jdbc.update("DELETE FROM messaging.message WHERE recipient LIKE 'retention-test%'");
        jdbc.update("DELETE FROM queue.message WHERE recipient LIKE 'retention-test%'");
        jdbc.update("DELETE FROM studio.audit_event WHERE action LIKE 'retention-test%'");
        jdbc.update("DELETE FROM studio.notification WHERE event LIKE 'retention-test%'");
        jdbc.update("DELETE FROM identity.account WHERE name LIKE 'retention-test%'");
        jdbc.update("DELETE FROM analytics.view_daily WHERE route LIKE '/retention-test%'");
        jdbc.update("DELETE FROM zelglihof.subscriber WHERE email LIKE 'retention-test%'");
        jdbc.update("DELETE FROM zelglihof.inquiry WHERE name = 'retention-test'");
        jdbc.update("DELETE FROM unclet.inquiry WHERE name = 'retention-test'");
        jdbc.update("DELETE FROM zelglihof.product_reservation WHERE name = 'retention-test'");
        jdbc.update("DELETE FROM jublawoma.donation_commitment WHERE name = 'retention-test'");
        jdbc.update("DELETE FROM jublawoma.donation WHERE title LIKE 'retention-test%'");
        jdbc.update("DELETE FROM unclet.review WHERE name = 'retention-test'");
        jdbc.update("DELETE FROM zelglihof.campaign WHERE subject LIKE 'retention-test%'");
    }

    @Test
    void schedulerIsEnabledByDefault() {
        assertThat(context.getBeansOfType(RetentionScheduler.class)).hasSize(1);
    }

    @Test
    void deletesOnlyEligibleRowsAndReturnsCountsPerCategory() {
        var now = OffsetDateTime.now();

        var q1 = insertQueue("retention-test-q1@example.test", now.minusDays(40));
        var m1 = insertMessage(q1, "SENT", now.minusDays(40));
        var q2 = insertQueue("retention-test-q2@example.test", now.minusDays(200));
        var m2 = insertMessage(q2, "FAILED", now.minusDays(200));
        var q3 = insertQueue("retention-test-q3@example.test", now.minusDays(40));
        var m3 = insertMessage(q3, "PENDING", now.minusDays(40));
        var q4 = insertQueue("retention-test-q4@example.test", now.minusDays(40));
        var q5 = insertQueue("retention-test-q5@example.test", now.minusDays(5));
        var m5 = insertMessage(q5, "SENT", now.minusDays(5));
        var q6 = insertQueue("retention-test-q6@example.test", now.minusDays(200));
        var m6 = insertMessage(q6, "PROCESSING", now.minusDays(200));
        var q7 = insertQueue("retention-test-q7@example.test", now.minusDays(200));
        var m7 = insertMessage(q7, "SENT", now.minusDays(200));
        insertAttempt(m7, now.minusDays(200));

        var oldAudit = insertAudit("retention-test-old", now.minusDays(600));
        var newAudit = insertAudit("retention-test-new", now.minusDays(10));

        var accountId = insertRetentionAccount("retention-test-account");
        var oldNotification = insertNotification(accountId, "retention-test-old", now.minusDays(200));
        var newNotification = insertNotification(accountId, "retention-test-new", now.minusDays(10));
        var oldSession = insertSession(accountId, now.minusDays(31));
        var retainedSession = insertSession(accountId, now.minusDays(30).plusMinutes(1));
        var liveSession = insertSession(accountId, now.minusDays(1));

        insertView("zelglihof", LocalDate.now().minusDays(800), "/retention-test-old");
        insertView("zelglihof", LocalDate.now().minusDays(760), "/retention-test-boundary");
        insertView("zelglihof", LocalDate.now().minusDays(100), "/retention-test-new");

        var pendingOld =
                insertSubscriber("retention-test-pending-old@example.test", "pending", now.minusDays(10), null, null);
        insertSubscriber("retention-test-pending-new@example.test", "pending", now.minusDays(2), null, null);
        var activeOld = insertSubscriber(
                "retention-test-active-old@example.test", "active", now.minusDays(500), now.minusDays(499), null);
        var unsubscribedOld = insertSubscriber(
                "retention-test-unsubscribed-old@example.test",
                "unsubscribed",
                now.minusDays(500),
                now.minusDays(499),
                now.minusDays(400));
        insertSubscriber(
                "retention-test-unsubscribed-new@example.test",
                "unsubscribed",
                now.minusDays(500),
                now.minusDays(499),
                now.minusDays(100));

        var zgCompletedOld = insertZelglihofInquiry("completed", now.minusDays(800), now.minusDays(800));
        var zgCancelledOld = insertZelglihofInquiry("cancelled", now.minusDays(800), now.minusDays(800));
        var zgCompletedNew = insertZelglihofInquiry("completed", now.minusDays(100), now.minusDays(100));
        var zgInProgressOld = insertZelglihofInquiry("in-progress", now.minusDays(800), now.minusDays(800));
        var zgNewOld = insertZelglihofInquiry("new", now.minusDays(800), now.minusDays(800));

        var ucCompletedOld = insertUncletInquiry("completed", now.minusDays(800), now.minusDays(800));
        var ucCancelledOld = insertUncletInquiry("cancelled", now.minusDays(800), now.minusDays(800));
        var ucCompletedNew = insertUncletInquiry("completed", now.minusDays(100), now.minusDays(100));
        var ucInProgressOld = insertUncletInquiry("in-progress", now.minusDays(800), now.minusDays(800));

        var resCompletedOld = insertReservation("completed", now.minusDays(800), now.minusDays(800));
        var resCancelledOld = insertReservation("cancelled", now.minusDays(800), now.minusDays(800));
        var resCompletedNew = insertReservation("completed", now.minusDays(800), now.minusDays(100));
        var resInProgressOld = insertReservation("in-progress", now.minusDays(800), now.minusDays(800));
        var resNewOld = insertReservation("new", now.minusDays(800), now.minusDays(800));

        var activeDonation =
                insertDonation("retention-test-active", now.minusDays(1), now.plusDays(1), now.minusDays(2));
        var endedDonation =
                insertDonation("retention-test-ended", now.minusDays(900), now.minusDays(800), now.minusDays(900));
        var commitmentEnded = insertCommitment(endedDonation, now.minusDays(800));
        var commitmentActive = insertCommitment(activeDonation, now.minusDays(800));
        var commitmentNoDonation = insertCommitment(null, now.minusDays(800));
        var commitmentNew = insertCommitment(endedDonation, now.minusDays(100));

        var reviewId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO unclet.review (id, stars, name, description, visible, created_at, updated_at)
                VALUES (?, 5, 'retention-test', 'Stays published', true, ?, ?)
                """, reviewId, now.minusDays(2000), now.minusDays(2000));
        var campaignId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.campaign (id, subject, body, status, created_at, updated_at)
                VALUES (?, 'retention-test-campaign', 'Body', 'draft', ?, ?)
                """, campaignId, now.minusDays(2000), now.minusDays(2000));

        var result = retention.run();

        assertThat(result.queueMessages()).isEqualTo(3);
        assertThat(result.messages()).isEqualTo(2);
        assertThat(result.sessions()).isEqualTo(1);
        assertThat(result.auditEvents()).isEqualTo(1);
        assertThat(result.notifications()).isEqualTo(1);
        assertThat(result.analyticsRows()).isEqualTo(1);
        assertThat(result.pendingSubscribers()).isEqualTo(1);
        assertThat(result.unsubscribedSubscribers()).isEqualTo(1);
        assertThat(result.zelglihofInquiries()).isEqualTo(2);
        assertThat(result.uncletInquiries()).isEqualTo(2);
        assertThat(result.zelglihofReservations()).isEqualTo(2);
        assertThat(result.jublawomaDonationCommitments()).isEqualTo(2);

        assertThat(rows("queue.message", q1)).isZero();
        assertThat(rows("queue.message", q2)).isZero();
        assertThat(rows("queue.message", q7)).isZero();
        assertThat(rows("queue.message", q3)).isEqualTo(1);
        assertThat(rows("queue.message", q4)).isEqualTo(1);
        assertThat(rows("queue.message", q5)).isEqualTo(1);
        assertThat(rows("queue.message", q6)).isEqualTo(1);

        assertThat(rows("messaging.message", m2)).isZero();
        assertThat(rows("messaging.message", m7)).isZero();
        assertThat(rows("messaging.message", m1)).isEqualTo(1);
        assertThat(rows("messaging.message", m3)).isEqualTo(1);
        assertThat(rows("messaging.message", m5)).isEqualTo(1);
        assertThat(rows("messaging.message", m6)).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM messaging.message_attempt WHERE message_id = ?", m7))
                .isZero();

        assertThat(rows("studio.audit_event", oldAudit)).isZero();
        assertThat(rows("studio.audit_event", newAudit)).isEqualTo(1);
        assertThat(rows("studio.notification", oldNotification)).isZero();
        assertThat(rows("studio.notification", newNotification)).isEqualTo(1);
        assertThat(rows("identity.account_session", oldSession)).isZero();
        assertThat(rows("identity.account_session", retainedSession)).isEqualTo(1);
        assertThat(rows("identity.account_session", liveSession)).isEqualTo(1);

        assertThat(count("SELECT count(*) FROM analytics.view_daily WHERE route = '/retention-test-old'"))
                .isZero();
        assertThat(count("SELECT count(*) FROM analytics.view_daily WHERE route = '/retention-test-boundary'"))
                .isEqualTo(1);
        assertThat(count("SELECT count(*) FROM analytics.view_daily WHERE route = '/retention-test-new'"))
                .isEqualTo(1);

        assertThat(rows("zelglihof.subscriber", pendingOld)).isZero();
        assertThat(rows("zelglihof.subscriber", unsubscribedOld)).isZero();
        assertThat(rows("zelglihof.subscriber", activeOld)).isEqualTo(1);
        assertThat(
                        count(
                                "SELECT count(*) FROM zelglihof.subscriber WHERE email IN "
                                        + "('retention-test-pending-new@example.test', 'retention-test-unsubscribed-new@example.test')"))
                .isEqualTo(2);

        assertThat(rows("zelglihof.inquiry", zgCompletedOld)).isZero();
        assertThat(rows("zelglihof.inquiry", zgCancelledOld)).isZero();
        assertThat(rows("zelglihof.inquiry", zgCompletedNew)).isEqualTo(1);
        assertThat(rows("zelglihof.inquiry", zgInProgressOld)).isEqualTo(1);
        assertThat(rows("zelglihof.inquiry", zgNewOld)).isEqualTo(1);

        assertThat(rows("unclet.inquiry", ucCompletedOld)).isZero();
        assertThat(rows("unclet.inquiry", ucCancelledOld)).isZero();
        assertThat(rows("unclet.inquiry", ucCompletedNew)).isEqualTo(1);
        assertThat(rows("unclet.inquiry", ucInProgressOld)).isEqualTo(1);

        assertThat(rows("zelglihof.product_reservation", resCompletedOld)).isZero();
        assertThat(rows("zelglihof.product_reservation", resCancelledOld)).isZero();
        assertThat(rows("zelglihof.product_reservation", resCompletedNew)).isEqualTo(1);
        assertThat(rows("zelglihof.product_reservation", resInProgressOld)).isEqualTo(1);
        assertThat(rows("zelglihof.product_reservation", resNewOld)).isEqualTo(1);

        assertThat(rows("jublawoma.donation_commitment", commitmentEnded)).isZero();
        assertThat(rows("jublawoma.donation_commitment", commitmentNoDonation)).isZero();
        assertThat(rows("jublawoma.donation_commitment", commitmentActive)).isEqualTo(1);
        assertThat(rows("jublawoma.donation_commitment", commitmentNew)).isEqualTo(1);
        assertThat(rows("jublawoma.donation", activeDonation)).isEqualTo(1);
        assertThat(rows("jublawoma.donation", endedDonation)).isEqualTo(1);

        assertThat(rows("unclet.review", reviewId)).isEqualTo(1);
        assertThat(rows("zelglihof.campaign", campaignId)).isEqualTo(1);

        var second = retention.run();
        assertThat(second).isEqualTo(new RetentionResult(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
        assertThat(rows("messaging.message", m1)).isEqualTo(1);
        assertThat(rows("studio.audit_event", newAudit)).isEqualTo(1);
    }

    private UUID insertQueue(String recipient, OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO queue.message (id, site, type, sender, recipient, subject, text, created_at, updated_at)
                VALUES (?, 'zelglihof', 'email', 'sender@example.test', ?, 'Retention test', 'Body', ?, ?)
                """, id, recipient, createdAt, createdAt);
        return id;
    }

    private UUID insertMessage(UUID queueId, String status, OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        var attempts = "PENDING".equals(status) ? 0 : 1;
        var availableAt = "PENDING".equals(status) ? createdAt : null;
        var lockedAt = "PROCESSING".equals(status) ? createdAt : null;
        var finishedAt = "SENT".equals(status) || "FAILED".equals(status) ? createdAt : null;
        jdbc.update(
                """
                INSERT INTO messaging.message (id, queue_id, site, type, sender, recipient, subject, text, status,
                    attempt_count, available_at, locked_at, requested_at, finished_at, created_at, updated_at)
                VALUES (?, ?, 'zelglihof', 'email', 'sender@example.test', 'retention-test-message@example.test',
                    'Retention test', 'Body', ?, ?, ?, ?, ?, ?, ?, ?)
                """, id, queueId, status, attempts, availableAt, lockedAt, createdAt, finishedAt, createdAt, createdAt);
        return id;
    }

    private void insertAttempt(UUID messageId, OffsetDateTime createdAt) {
        jdbc.update("""
                INSERT INTO messaging.message_attempt (message_id, attempt_number, outcome, started_at, finished_at,
                    created_at, updated_at)
                VALUES (?, 1, 'SENT', ?, ?, ?, ?)
                """, messageId, createdAt, createdAt, createdAt, createdAt);
    }

    private UUID insertAudit(String action, OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO studio.audit_event (id, created_at, site, actor_name, action, entity)
                VALUES (?, ?, 'studio', 'retention-test', ?, 'account')
                """, id, createdAt, action);
        return id;
    }

    private UUID insertRetentionAccount(String name) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account (id, name, email, password_hash, enabled, created_at, updated_at)
                VALUES (?, ?, ?, 'x', true, ?, ?)
                """, id, name, name + "@example.test", now, now);
        return id;
    }

    private UUID insertSession(UUID accountId, OffsetDateTime expiresAt) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update("""
                INSERT INTO identity.account_session (id, account_id, token_hash, expires_at, last_seen_at,
                    created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, id, accountId, "retention-test-" + id, expiresAt, now, now, now);
        return id;
    }

    private UUID insertNotification(UUID accountId, String event, OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO studio.notification (id, account_id, site, event, entity, title, body, created_at)
                VALUES (?, ?, 'zelglihof', ?, 'inquiry', 'Retention test', 'Body', ?)
                """, id, accountId, event, createdAt);
        return id;
    }

    private void insertView(String site, LocalDate day, String route) {
        jdbc.update("""
                INSERT INTO analytics.view_daily (site, day, route, views)
                VALUES (?, ?, ?, 1)
                """, site, day, route);
    }

    private UUID insertSubscriber(
            String email,
            String status,
            OffsetDateTime requestedAt,
            OffsetDateTime confirmedAt,
            OffsetDateTime unsubscribedAt) {
        var id = UUID.randomUUID();
        var now = OffsetDateTime.now();
        jdbc.update(
                """
                INSERT INTO zelglihof.subscriber (id, email, status, requested_at, confirmed_at, unsubscribed_at,
                    confirmation_token_hash, unsubscribe_token, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                email,
                status,
                requestedAt,
                confirmedAt,
                unsubscribedAt,
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                now,
                now);
        return id;
    }

    private UUID insertZelglihofInquiry(String status, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.inquiry (id, status, subject, name, phone, email, message, created_at, updated_at)
                VALUES (?, ?, 'other', 'retention-test', '+41 79 000 00 00', 'retention-test@example.test',
                    'Message', ?, ?)
                """, id, status, createdAt, updatedAt);
        return id;
    }

    private UUID insertUncletInquiry(String status, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO unclet.inquiry (id, status, name, email, phone, created_at, updated_at)
                VALUES (?, ?, 'retention-test', 'retention-test@example.test', '+41 79 000 00 00', ?, ?)
                """, id, status, createdAt, updatedAt);
        return id;
    }

    private UUID insertReservation(String status, OffsetDateTime createdAt, OffsetDateTime updatedAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO zelglihof.product_reservation (id, product_name, variant_name, variant_price, name, phone,
                    quantity, status, created_at, updated_at)
                VALUES (?, 'retention-test', 'Standard', '10.00', 'retention-test', '+41 79 000 00 00', 1, ?, ?, ?)
                """, id, status, createdAt, updatedAt);
        return id;
    }

    private UUID insertDonation(
            String title, OffsetDateTime startsAt, OffsetDateTime endsAt, OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO jublawoma.donation (id, title, description, contact, starts_at, ends_at, created_at, updated_at)
                VALUES (?, ?, 'Description', 'contact@example.test', ?, ?, ?, ?)
                """, id, title, startsAt, endsAt, createdAt, createdAt);
        return id;
    }

    private UUID insertCommitment(UUID donationId, OffsetDateTime createdAt) {
        var id = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO jublawoma.donation_commitment (id, donation_id, donation_title, item_name, item_quantity,
                    step, unit, name, phone, quantity, created_at, updated_at)
                VALUES (?, ?, 'retention-test', 'Item', ?, 1, 'Stk', 'retention-test', '+41 79 000 00 00', ?, ?, ?)
                """, id, donationId, BigDecimal.ONE, BigDecimal.ONE, createdAt, createdAt);
        return id;
    }

    private int rows(String table, UUID id) {
        return count("SELECT count(*) FROM " + table + " WHERE id = ?", id);
    }

    private int count(String sql, Object... args) {
        var value = jdbc.queryForObject(sql, Integer.class, args);
        return value == null ? 0 : value;
    }
}
