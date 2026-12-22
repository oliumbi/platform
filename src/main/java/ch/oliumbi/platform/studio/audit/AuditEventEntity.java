package ch.oliumbi.platform.studio.audit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_event", schema = "studio")
public class AuditEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(columnDefinition = "text")
    private String site;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(name = "actor_name", nullable = false, columnDefinition = "text")
    private String actorName;

    @Column(nullable = false, columnDefinition = "text")
    private String action;

    @Column(nullable = false, columnDefinition = "text")
    private String entity;

    @Column(name = "entity_id", columnDefinition = "text")
    private String entityId;

    @Column(columnDefinition = "text")
    private String summary;

    protected AuditEventEntity() {}

    public AuditEventEntity(
            String site,
            UUID actorId,
            String actorName,
            String action,
            String entity,
            String entityId,
            String summary,
            Instant createdAt) {
        this.site = site;
        this.actorId = actorId;
        this.actorName = actorName;
        this.action = action;
        this.entity = entity;
        this.entityId = entityId;
        this.summary = summary;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getSite() {
        return site;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getActorName() {
        return actorName;
    }

    public String getAction() {
        return action;
    }

    public String getEntity() {
        return entity;
    }

    public String getEntityId() {
        return entityId;
    }

    public String getSummary() {
        return summary;
    }
}
