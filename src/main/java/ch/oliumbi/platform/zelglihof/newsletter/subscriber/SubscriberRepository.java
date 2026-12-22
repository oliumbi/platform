package ch.oliumbi.platform.zelglihof.newsletter.subscriber;

import ch.oliumbi.platform.zelglihof.publicread.ZelglihofTimes;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

// JdbcTemplate stays for the advisory email lock, consent-chain upsert and
// FOR UPDATE row locks that serialize subscription, confirmation and
// unsubscribe races; these are locking/upsert operations, not plain CRUD.
@Repository
public class SubscriberRepository {

    private static final String COLUMNS = """
            id, email, status, requested_at, confirmed_at, unsubscribed_at,
            confirmation_token_hash, unsubscribe_token, created_at, updated_at
            """;

    private final JdbcTemplate jdbc;

    public SubscriberRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void lockEmail(String email) {
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))",
                resultSet -> null, email);
    }

    public SubscriberRow findByEmailForUpdate(String email) {
        return first("SELECT " + COLUMNS + " FROM zelglihof.subscriber WHERE email = ? FOR UPDATE", email);
    }

    public SubscriberRow findByIdForUpdate(UUID id) {
        return first("SELECT " + COLUMNS + " FROM zelglihof.subscriber WHERE id = ? FOR UPDATE", id);
    }

    public SubscriberRow findById(UUID id) {
        return first("SELECT " + COLUMNS + " FROM zelglihof.subscriber WHERE id = ?", id);
    }

    public SubscriberRow findByConfirmationHashForUpdate(String hash) {
        return first("SELECT " + COLUMNS + " FROM zelglihof.subscriber WHERE confirmation_token_hash = ? FOR UPDATE", hash);
    }

    public SubscriberRow findByUnsubscribeTokenForUpdate(String token) {
        return first("SELECT " + COLUMNS + " FROM zelglihof.subscriber WHERE unsubscribe_token = ? FOR UPDATE", token);
    }

    public List<SubscriberRow> list(int page, int size, int fetchSize, String search, String status) {
        var sql = new StringBuilder("SELECT " + COLUMNS + " FROM zelglihof.subscriber WHERE 1=1");
        var args = new ArrayList<Object>();
        if (search != null && !search.isBlank()) {
            sql.append(" AND email ILIKE ? ESCAPE '\\'");
            args.add("%" + escapeLike(search.trim()) + "%");
        }
        if (status != null && !status.isBlank()) {
            sql.append(" AND status = ?");
            args.add(status);
        }
        sql.append(" ORDER BY created_at DESC, id ASC LIMIT ? OFFSET ?");
        args.add(fetchSize);
        args.add(page * size);
        return jdbc.query(sql.toString(), (resultSet, row) -> map(resultSet), args.toArray());
    }

    public int upsertRequest(String email, String confirmationHash, String unsubscribeToken, Instant now) {
        var timestamp = ZelglihofTimes.offset(now);
        return jdbc.update("""
                INSERT INTO zelglihof.subscriber (
                    id, email, status, requested_at, confirmation_token_hash,
                    unsubscribe_token, created_at, updated_at
                )
                VALUES (?, ?, 'pending', ?, ?, ?, ?, ?)
                ON CONFLICT (email) DO UPDATE SET
                    status = 'pending',
                    requested_at = EXCLUDED.requested_at,
                    confirmed_at = NULL,
                    unsubscribed_at = NULL,
                    confirmation_token_hash = EXCLUDED.confirmation_token_hash,
                    updated_at = EXCLUDED.updated_at
                """,
                UUID.randomUUID(),
                email,
                timestamp,
                confirmationHash,
                unsubscribeToken,
                timestamp,
                timestamp);
    }

    public int restartConfirmation(UUID id, String email, String confirmationHash, Instant now) {
        var timestamp = ZelglihofTimes.offset(now);
        return jdbc.update("""
                UPDATE zelglihof.subscriber
                SET email = ?,
                    status = 'pending',
                    requested_at = ?,
                    confirmed_at = NULL,
                    unsubscribed_at = NULL,
                    confirmation_token_hash = ?,
                    updated_at = ?
                WHERE id = ?
                """, email, timestamp, confirmationHash, timestamp, id);
    }

    public int changeEmail(UUID id, String email, Instant now) {
        return jdbc.update("""
                UPDATE zelglihof.subscriber
                SET email = ?, updated_at = ?
                WHERE id = ?
                """, email, ZelglihofTimes.offset(now), id);
    }

    public int confirm(UUID id, Instant now) {
        var timestamp = ZelglihofTimes.offset(now);
        return jdbc.update("""
                UPDATE zelglihof.subscriber
                SET status = 'active',
                    confirmed_at = ?,
                    unsubscribed_at = NULL,
                    updated_at = ?
                WHERE id = ?
                """, timestamp, timestamp, id);
    }

    public int unsubscribe(UUID id, Instant now) {
        var timestamp = ZelglihofTimes.offset(now);
        return jdbc.update("""
                UPDATE zelglihof.subscriber
                SET status = 'unsubscribed',
                    unsubscribed_at = ?,
                    updated_at = ?
                WHERE id = ?
                """, timestamp, timestamp, id);
    }

    public int delete(UUID id) {
        return jdbc.update("DELETE FROM zelglihof.subscriber WHERE id = ?", id);
    }

    private SubscriberRow first(String sql, Object... args) {
        var rows = jdbc.query(sql, (resultSet, row) -> map(resultSet), args);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private static SubscriberRow map(ResultSet resultSet) throws SQLException {
        return new SubscriberRow(
                resultSet.getObject("id", UUID.class),
                resultSet.getString("email"),
                resultSet.getString("status"),
                ZelglihofTimes.instant(resultSet, "requested_at"),
                ZelglihofTimes.instant(resultSet, "confirmed_at"),
                ZelglihofTimes.instant(resultSet, "unsubscribed_at"),
                resultSet.getString("confirmation_token_hash"),
                resultSet.getString("unsubscribe_token"),
                ZelglihofTimes.instant(resultSet, "created_at"),
                ZelglihofTimes.instant(resultSet, "updated_at"));
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    public record SubscriberRow(
            UUID id,
            String email,
            String status,
            Instant requestedAt,
            Instant confirmedAt,
            Instant unsubscribedAt,
            String confirmationTokenHash,
            String unsubscribeToken,
            Instant createdAt,
            Instant updatedAt) {
    }
}
