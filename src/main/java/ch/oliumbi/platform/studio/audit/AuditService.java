package ch.oliumbi.platform.studio.audit;

import ch.oliumbi.platform.identity.api.ActorResponse;
import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.studio.api.AuditEventResponse;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AuditService implements AuditRecorder {

    /*
     * Audit is a record of intent, not a transaction log: callers write it after
     * the mutation commits. A failed audit write must never turn a successful
     * mutation into an error, and it runs in its own transaction so a database
     * failure cannot poison a caller's transaction.
     */
    private static final Logger log = LoggerFactory.getLogger(AuditService.class);
    public static final Set<String> SCOPES = Set.of("jublawoma", "unclet", "zelglihof", "oliumbi", "studio");
    static final int MAX_LIMIT = 200;

    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactions;

    public AuditService(JdbcTemplate jdbc, PlatformTransactionManager transactionManager) {
        this.jdbc = jdbc;
        var template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transactions = template;
    }

    @Override
    public void record(ActorResponse actor, String site, String action, String entity, String entityId, String summary) {
        try {
            var scope = normalizeSite(site);
            transactions.executeWithoutResult(status -> jdbc.update("""
                    INSERT INTO studio.audit_event (site, actor_id, actor_name, action, entity, entity_id, summary)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, scope, actor.id(), actor.name(), action, entity, entityId, summary));
        } catch (RuntimeException exception) {
            log.error("audit write failed action={} entity={} entityId={}", action, entity, entityId, exception);
        }
    }

    public List<AuditEventResponse> list(String site, int limit) {
        var scope = normalizeSite(site);
        var bounded = Math.max(1, Math.min(limit, MAX_LIMIT));
        if (scope == null) {
            return jdbc.query("""
                    SELECT id, created_at, site, actor_name, action, entity, entity_id, summary
                    FROM studio.audit_event
                    ORDER BY created_at DESC, id DESC
                    LIMIT ?
                    """, (resultSet, row) -> new AuditEventResponse(
                    resultSet.getObject("id", UUID.class),
                    resultSet.getObject("created_at", OffsetDateTime.class).toInstant(),
                    resultSet.getString("site"),
                    resultSet.getString("actor_name"),
                    resultSet.getString("action"),
                    resultSet.getString("entity"),
                    resultSet.getString("entity_id"),
                    resultSet.getString("summary")), bounded);
        }
        return jdbc.query("""
                SELECT id, created_at, site, actor_name, action, entity, entity_id, summary
                FROM studio.audit_event
                WHERE site = ?
                ORDER BY created_at DESC, id DESC
                LIMIT ?
                """, (resultSet, row) -> new AuditEventResponse(
                resultSet.getObject("id", UUID.class),
                resultSet.getObject("created_at", OffsetDateTime.class).toInstant(),
                resultSet.getString("site"),
                resultSet.getString("actor_name"),
                resultSet.getString("action"),
                resultSet.getString("entity"),
                resultSet.getString("entity_id"),
                resultSet.getString("summary")), scope, bounded);
    }

    static String normalizeSite(String site) {
        if (site == null || site.isBlank()) {
            return null;
        }
        var normalized = site.trim();
        if (!SCOPES.contains(normalized)) {
            throw new IllegalArgumentException("Unknown audit scope: " + normalized);
        }
        return normalized;
    }
}
