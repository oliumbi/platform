package ch.oliumbi.platform.studio.api;

import java.time.Instant;
import java.util.UUID;

public record AuditEventResponse(
        UUID id,
        Instant createdAt,
        String site,
        String actorName,
        String action,
        String entity,
        String entityId,
        String summary) {
}
