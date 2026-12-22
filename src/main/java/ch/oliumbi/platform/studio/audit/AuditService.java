package ch.oliumbi.platform.studio.audit;

import ch.oliumbi.platform.identity.api.ActorResponse;
import ch.oliumbi.platform.identity.api.AuditRecorder;
import ch.oliumbi.platform.studio.api.AuditEventResponse;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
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

    private final AuditEventRepository events;
    private final TransactionTemplate transactions;

    public AuditService(AuditEventRepository events, PlatformTransactionManager transactionManager) {
        this.events = events;
        var template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.transactions = template;
    }

    @Override
    public void record(
            ActorResponse actor, String site, String action, String entity, String entityId, String summary) {
        try {
            var scope = normalizeSite(site);
            transactions.executeWithoutResult(status -> events.save(new AuditEventEntity(
                    scope, actor.id(), actor.name(), action, entity, entityId, summary, Instant.now())));
        } catch (RuntimeException exception) {
            log.error("audit write failed action={} entity={} entityId={}", action, entity, entityId, exception);
        }
    }

    @Transactional(readOnly = true)
    public List<AuditEventResponse> list(String site, int limit) {
        var scope = normalizeSite(site);
        var bounded = Math.max(1, Math.min(limit, MAX_LIMIT));
        var page = PageRequest.of(0, bounded);
        var rows = scope == null
                ? events.findAllByOrderByCreatedAtDescIdDesc(page)
                : events.findBySiteOrderByCreatedAtDescIdDesc(scope, page);
        return rows.stream().map(AuditService::toResponse).toList();
    }

    private static AuditEventResponse toResponse(AuditEventEntity event) {
        return new AuditEventResponse(
                event.getId(),
                event.getCreatedAt(),
                event.getSite(),
                event.getActorName(),
                event.getAction(),
                event.getEntity(),
                event.getEntityId(),
                event.getSummary());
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
