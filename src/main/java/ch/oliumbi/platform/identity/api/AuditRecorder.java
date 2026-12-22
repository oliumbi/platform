package ch.oliumbi.platform.identity.api;

/**
 * Audit write port owned by identity so mutation modules can record intent
 * without depending on the studio audit module. Studio provides the
 * failure-swallowing implementation.
 */
public interface AuditRecorder {
    void record(ActorResponse actor, String site, String action, String entity, String entityId, String summary);
}
