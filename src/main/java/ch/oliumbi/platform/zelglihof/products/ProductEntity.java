package ch.oliumbi.platform.zelglihof.products;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "product", schema = "zelglihof")
public class ProductEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Transient
    private boolean newEntity = true;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private String body;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(nullable = false)
    private boolean visible;

    @Column(nullable = false)
    private boolean reservable;

    @Column(name = "starts_at")
    private OffsetDateTime startsAt;

    @Column(name = "ends_at")
    private OffsetDateTime endsAt;

    @Column(name = "archived_at")
    private OffsetDateTime archivedAt;

    @Column(name = "archived_by")
    private String archivedBy;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected ProductEntity() {
    }

    public ProductEntity(UUID id,
                         String name,
                         String description,
                         String body,
                         UUID imageId,
                         boolean visible,
                         boolean reservable,
                         OffsetDateTime startsAt,
                         OffsetDateTime endsAt,
                         OffsetDateTime createdAt,
                         OffsetDateTime updatedAt) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.body = body;
        this.imageId = imageId;
        this.visible = visible;
        this.reservable = reservable;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void update(String name,
                       String description,
                       String body,
                       UUID imageId,
                       boolean visible,
                       boolean reservable,
                       OffsetDateTime startsAt,
                       OffsetDateTime endsAt,
                       OffsetDateTime updatedAt) {
        this.name = name;
        this.description = description;
        this.body = body;
        this.imageId = imageId;
        this.visible = visible;
        this.reservable = reservable;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.updatedAt = updatedAt;
    }

    public void archive(String actor, OffsetDateTime timestamp) {
        this.archivedAt = timestamp;
        this.archivedBy = actor;
        this.updatedAt = timestamp;
    }

    @PostLoad
    @PostPersist
    private void markPersisted() {
        newEntity = false;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getBody() {
        return body;
    }

    public UUID getImageId() {
        return imageId;
    }

    public boolean isVisible() {
        return visible;
    }

    public boolean isReservable() {
        return reservable;
    }

    public OffsetDateTime getStartsAt() {
        return startsAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }

    public OffsetDateTime getArchivedAt() {
        return archivedAt;
    }

    public String getArchivedBy() {
        return archivedBy;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
