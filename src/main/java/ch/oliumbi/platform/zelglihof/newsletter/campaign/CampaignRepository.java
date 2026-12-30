package ch.oliumbi.platform.zelglihof.newsletter.campaign;

import ch.oliumbi.platform.zelglihof.publicread.ZelglihofTimes;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

// JdbcTemplate stays for the draft row lock (FOR UPDATE), the optimistic
// update token, keyset recipient batches and the messaging delivery read
// model; these are locking/read-model queries rather than plain CRUD.
@Repository
public class CampaignRepository {

    // Stored campaigns are only draft or queued (V015). Once queued, the
    // effective state is derived from the delivery read model: still queued
    // while recipients are in the queue or pending/processing, failed when
    // terminal failures remain, otherwise sent.
    private static final String EFFECTIVE_STATUS = """
            CASE
                WHEN c.status <> 'queued' THEN c.status
                WHEN c.recipient_count = 0 THEN 'queued'
                WHEN (
                    SELECT count(*) FILTER (WHERE m.status IN ('SENT', 'FAILED'))
                    FROM messaging.message m
                    WHERE m.correlation_id = c.id
                ) < c.recipient_count THEN 'queued'
                WHEN EXISTS (
                    SELECT 1
                    FROM messaging.message m
                    WHERE m.correlation_id = c.id AND m.status IN ('PENDING', 'PROCESSING')
                ) THEN 'queued'
                WHEN EXISTS (
                    SELECT 1
                    FROM messaging.message m
                    WHERE m.correlation_id = c.id AND m.status = 'FAILED'
                ) THEN 'failed'
                ELSE 'sent'
            END
            """;

    private static final String COLUMNS = """
            c.id, c.subject, c.body, c.recipient_count, c.created_at, c.updated_at,
            """ + EFFECTIVE_STATUS + " AS status";

    private final JdbcTemplate jdbc;

    public CampaignRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<CampaignRow> list(int page, int size, int fetchSize, String search, String status) {
        var sql = new StringBuilder("SELECT " + COLUMNS + " FROM zelglihof.campaign c WHERE 1=1");
        var args = new ArrayList<Object>();
        if (search != null && !search.isBlank()) {
            sql.append(" AND c.subject ILIKE ? ESCAPE '\\'");
            args.add("%" + escapeLike(search.trim()) + "%");
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND (").append(EFFECTIVE_STATUS).append(") = ?");
            args.add(status);
        }
        sql.append(" ORDER BY c.created_at DESC, c.id ASC LIMIT ? OFFSET ?");
        args.add(fetchSize);
        args.add(page * size);
        return jdbc.query(sql.toString(), (resultSet, row) -> map(resultSet), args.toArray());
    }

    public CampaignRow get(UUID id) {
        var rows = jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.campaign c WHERE c.id = ?",
                (resultSet, row) -> map(resultSet),
                id);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public CampaignRow lock(UUID id) {
        var rows = jdbc.query(
                "SELECT " + COLUMNS + " FROM zelglihof.campaign c WHERE c.id = ? FOR UPDATE OF c",
                (resultSet, row) -> map(resultSet),
                id);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public void insert(UUID id, String subject, String body, Instant now) {
        var timestamp = ZelglihofTimes.offset(now);
        jdbc.update("""
                INSERT INTO zelglihof.campaign (
                    id, subject, body, status, recipient_count, created_at, updated_at
                )
                VALUES (?, ?, ?, 'draft', 0, ?, ?)
                """, id, subject, body, timestamp, timestamp);
    }

    public CampaignRow update(UUID id, String subject, String body, Instant expectedUpdatedAt) {
        var expected = OffsetDateTime.ofInstant(expectedUpdatedAt, ZoneOffset.UTC);
        var rows = jdbc.query("""
                UPDATE zelglihof.campaign
                SET subject = ?,
                    body = ?,
                    updated_at = GREATEST(clock_timestamp(), updated_at + interval '1 microsecond')
                WHERE id = ? AND status = 'draft' AND updated_at = ?
                RETURNING id, subject, body, status, recipient_count, created_at, updated_at
                """, (resultSet, row) -> map(resultSet), subject, body, id, expected);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    public int deleteDraft(UUID id) {
        return jdbc.update("DELETE FROM zelglihof.campaign WHERE id = ? AND status = 'draft'", id);
    }

    public void markQueued(UUID id, int recipientCount, Instant now) {
        jdbc.update("""
                UPDATE zelglihof.campaign
                SET status = 'queued', recipient_count = ?, updated_at = ?
                WHERE id = ?
                """, recipientCount, ZelglihofTimes.offset(now), id);
    }

    public int countActiveRecipients() {
        var count =
                jdbc.queryForObject("SELECT count(*) FROM zelglihof.subscriber WHERE status = 'active'", Long.class);
        return count == null ? 0 : Math.toIntExact(count);
    }

    public List<RecipientRow> recipients(UUID afterId, int limit) {
        if (afterId == null) {
            return jdbc.query("""
                    SELECT id, email, unsubscribe_token
                    FROM zelglihof.subscriber
                    WHERE status = 'active'
                    ORDER BY id ASC
                    LIMIT ?
                    FOR SHARE
                    """, (resultSet, row) -> recipient(resultSet), limit);
        }
        return jdbc.query("""
                SELECT id, email, unsubscribe_token
                FROM zelglihof.subscriber
                WHERE status = 'active' AND id > ?
                ORDER BY id ASC
                LIMIT ?
                FOR SHARE
                """, (resultSet, row) -> recipient(resultSet), afterId, limit);
    }

    public RecipientRow recipientByEmail(String email) {
        var rows = jdbc.query("""
                SELECT id, email, unsubscribe_token
                FROM zelglihof.subscriber
                WHERE email = ?
                LIMIT 1
                """, (resultSet, row) -> recipient(resultSet), email);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    // Delivery summary is a deliberate read model over the messaging module's
    // correlation id; no messaging internals or repositories cross this module.
    public DeliveryCounts deliveryCounts(UUID campaignId) {
        return jdbc.queryForObject(
                """
                SELECT
                    count(*) FILTER (WHERE status = 'PENDING') AS pending,
                    count(*) FILTER (WHERE status = 'PROCESSING') AS processing,
                    count(*) FILTER (WHERE status = 'SENT') AS sent,
                    count(*) FILTER (WHERE status = 'FAILED') AS failed
                FROM messaging.message
                WHERE correlation_id = ?
                """,
                (resultSet, row) -> new DeliveryCounts(
                        resultSet.getLong("pending"),
                        resultSet.getLong("processing"),
                        resultSet.getLong("sent"),
                        resultSet.getLong("failed")),
                campaignId);
    }

    public List<FailedMessageRow> failedMessages(UUID campaignId, int limit) {
        return jdbc.query(
                """
                SELECT id, recipient, subject, attempt_count, finished_at
                FROM messaging.message
                WHERE correlation_id = ? AND status = 'FAILED'
                ORDER BY created_at DESC, id DESC
                LIMIT ?
                """,
                (resultSet, row) -> new FailedMessageRow(
                        resultSet.getObject("id", UUID.class),
                        resultSet.getString("recipient"),
                        resultSet.getString("subject"),
                        resultSet.getInt("attempt_count"),
                        ZelglihofTimes.instant(resultSet, "finished_at")),
                campaignId,
                limit);
    }

    private static RecipientRow recipient(ResultSet resultSet) throws SQLException {
        return new RecipientRow(
                resultSet.getObject("id", UUID.class),
                resultSet.getString("email"),
                resultSet.getString("unsubscribe_token"));
    }

    private static CampaignRow map(ResultSet resultSet) throws SQLException {
        return new CampaignRow(
                resultSet.getObject("id", UUID.class),
                resultSet.getString("subject"),
                resultSet.getString("body"),
                resultSet.getString("status"),
                resultSet.getInt("recipient_count"),
                ZelglihofTimes.instant(resultSet, "created_at"),
                ZelglihofTimes.instant(resultSet, "updated_at"));
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public record CampaignRow(
            UUID id,
            String subject,
            String body,
            String status,
            int recipientCount,
            Instant createdAt,
            Instant updatedAt) {}

    public record RecipientRow(UUID id, String email, String unsubscribeToken) {}

    public record DeliveryCounts(long pending, long processing, long sent, long failed) {

        long total() {
            return sent + failed + pending + processing;
        }
    }

    public record FailedMessageRow(UUID id, String recipient, String subject, int attemptCount, Instant finishedAt) {}
}
