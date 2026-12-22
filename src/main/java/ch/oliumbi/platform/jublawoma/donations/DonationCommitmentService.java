package ch.oliumbi.platform.jublawoma.donations;

import ch.oliumbi.platform.notifications.api.NotificationContent;
import ch.oliumbi.platform.notifications.api.NotificationsService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DonationCommitmentService {

    private static final String SITE = "jublawoma";
    private static final String NOTIFICATION_EVENT = "jublawoma.donation";
    private static final String NOTIFICATION_ENTITY = "donation-commitment";

    private final JdbcTemplate jdbc;
    private final NotificationsService notifications;
    private final DonationEmails emails;
    private final String senderEmail;

    public DonationCommitmentService(JdbcTemplate jdbc,
                                     NotificationsService notifications,
                                     DonationEmails emails,
                                     @Value("${MESSAGING_SENDER_EMAIL:scharleitung@jublawoma.ch}") String senderEmail) {
        this.jdbc = jdbc;
        this.notifications = notifications;
        this.emails = emails;
        this.senderEmail = senderEmail;
    }

    @Transactional
    public DonationCommitmentResponse commit(DonationCommitmentRequest input) {
        var reference = referenceFor(input.submissionId());
        var committed = DonationCommitmentResponse.committed(reference);

        // Honeypot: a filled hidden field marks a scripted submit. Return the
        // success shape without writes, capacity checks or notification.
        if (isHoneypot(input)) {
            return committed;
        }

        // Lock the item first so concurrent fills serialize; the replay check
        // runs after the lock so a retry observes the original committed
        // outcome even if the donation window has closed since.
        var item = lockItem(input);
        if (existsBySubmissionId(input.submissionId())) {
            return committed;
        }
        if (item == null) {
            return DonationCommitmentResponse.outcome("not-found");
        }
        var rejection = rejection(input, item);
        if (rejection != null) {
            return DonationCommitmentResponse.outcome(rejection);
        }

        var quantity = new BigDecimal(input.quantity());
        var committedQuantity = committedQuantity(item.itemId());
        if (committedQuantity.add(quantity).compareTo(item.quantity()) > 0) {
            return DonationCommitmentResponse.outcome("oversold");
        }

        var commitmentId = UUID.randomUUID();
        var now = OffsetDateTime.now();
        // The unique submission index absorbs a lost insert race to one row,
        // so a duplicate race cannot dispatch a second notification or email.
        if (!insert(commitmentId, input, item, quantity, now)) {
            return committed;
        }

        dispatchNotification(commitmentId, input, item, reference);
        return committed;
    }

    private static boolean isHoneypot(DonationCommitmentRequest input) {
        return input.website() != null && !input.website().isEmpty();
    }

    private static String rejection(DonationCommitmentRequest input, DonationItemLock item) {
        if (!item.active()) {
            return "inactive";
        }
        if (!DonationDecimals.validIncrement(input.quantity(), item.step().toPlainString())) {
            return "invalid-increment";
        }
        return null;
    }

    private void dispatchNotification(UUID commitmentId,
                                      DonationCommitmentRequest input,
                                      DonationItemLock item,
                                      String reference) {
        notifications.dispatch(
                new NotificationContent(
                        NOTIFICATION_EVENT,
                        SITE,
                        NOTIFICATION_ENTITY,
                        commitmentId,
                        "Neue Spenden-Zusage: " + item.name(),
                        notificationBody(input, item)),
                recipient -> emails.notification(
                        input,
                        item.donationTitle(),
                        item.name(),
                        item.unit(),
                        reference,
                        recipient.email(),
                        senderEmail));
    }

    private DonationItemLock lockItem(DonationCommitmentRequest input) {
        var sql = new StringBuilder("""
                SELECT d.id AS donation_id,
                       d.title AS donation_title,
                       i.id AS item_id,
                       i.name AS item_name,
                       i.detail AS item_detail,
                       i.quantity::text AS item_quantity,
                       i.step::text AS step,
                       i.unit AS unit,
                       (d.starts_at <= now() AND d.ends_at >= now()) AS active
                FROM jublawoma.donation d
                JOIN jublawoma.donation_item i ON i.donation_id = d.id
                WHERE i.id = ?
                """);
        if (input.donationId() != null) {
            sql.append(" AND d.id = ?");
        }
        sql.append(" FOR UPDATE");

        var rows = input.donationId() == null
                ? jdbc.query(sql.toString(), (resultSet, row) -> lockRow(resultSet), input.itemId())
                : jdbc.query(sql.toString(), (resultSet, row) -> lockRow(resultSet), input.itemId(), input.donationId());
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private static DonationItemLock lockRow(java.sql.ResultSet resultSet) throws java.sql.SQLException {
        return new DonationItemLock(
                resultSet.getObject("donation_id", UUID.class),
                resultSet.getString("donation_title"),
                resultSet.getObject("item_id", UUID.class),
                resultSet.getString("item_name"),
                resultSet.getString("item_detail"),
                new BigDecimal(resultSet.getString("item_quantity")),
                new BigDecimal(resultSet.getString("step")),
                resultSet.getString("unit"),
                resultSet.getBoolean("active"));
    }

    private boolean existsBySubmissionId(UUID submissionId) {
        return !jdbc.query("""
                SELECT 1
                FROM jublawoma.donation_commitment
                WHERE submission_id = ?
                LIMIT 1
                """, (resultSet, row) -> 1, submissionId).isEmpty();
    }

    private BigDecimal committedQuantity(UUID itemId) {
        var text = jdbc.queryForObject("""
                SELECT COALESCE(SUM(quantity), 0)::text
                FROM jublawoma.donation_commitment
                WHERE donation_item_id = ?
                """, String.class, itemId);
        return text == null ? BigDecimal.ZERO : new BigDecimal(text);
    }

    private boolean insert(UUID commitmentId,
                           DonationCommitmentRequest input,
                           DonationItemLock item,
                           BigDecimal quantity,
                           OffsetDateTime now) {
        var note = input.note() == null || input.note().isBlank() ? null : input.note();
        return jdbc.update("""
                INSERT INTO jublawoma.donation_commitment (
                    id, donation_id, donation_item_id, donation_title, item_name, item_detail,
                    item_quantity, step, unit, name, phone, quantity, note, submission_id,
                    created_at, updated_at
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (submission_id) DO NOTHING
                """,
                commitmentId,
                item.donationId(),
                item.itemId(),
                item.donationTitle(),
                item.name(),
                item.detail(),
                item.quantity(),
                item.step(),
                item.unit(),
                input.name(),
                input.phone(),
                quantity,
                note,
                input.submissionId(),
                now,
                now) > 0;
    }

    private static String notificationBody(DonationCommitmentRequest input, DonationItemLock item) {
        var body = input.name() + " \u00b7 " + input.quantity() + " " + item.unit() + " \u00b7 " + input.phone();
        return input.note() == null || input.note().isBlank() ? body : body + " \u00b7 " + input.note();
    }

    static String referenceFor(UUID submissionId) {
        try {
            var digest = MessageDigest.getInstance("SHA-256")
                    .digest(submissionId.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().withUpperCase().formatHex(digest).substring(0, 12);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private record DonationItemLock(
            UUID donationId,
            String donationTitle,
            UUID itemId,
            String name,
            String detail,
            BigDecimal quantity,
            BigDecimal step,
            String unit,
            boolean active) {
    }
}
