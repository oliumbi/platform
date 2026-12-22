package ch.oliumbi.platform.jublawoma.promotions;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

@Entity
@Table(name = "promotion", schema = "jublawoma")
public class PromotionEntity implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private String link;

    @Column(name = "image_id")
    private UUID imageId;

    @Column(name = "starts_at", nullable = false)
    private OffsetDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private OffsetDateTime endsAt;

    @Column(name = "created_at", nullable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @Transient
    private boolean newEntity;

    protected PromotionEntity() {
    }

    public PromotionEntity(UUID id,
                           String title,
                           String description,
                           String link,
                           UUID imageId,
                           OffsetDateTime startsAt,
                           OffsetDateTime endsAt,
                           OffsetDateTime createdAt,
                           OffsetDateTime updatedAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.link = link;
        this.imageId = imageId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.newEntity = true;
    }

    @Override
    public boolean isNew() {
        return newEntity;
    }

    public void update(String title,
                       String description,
                       String link,
                       UUID imageId,
                       OffsetDateTime startsAt,
                       OffsetDateTime endsAt,
                       OffsetDateTime updatedAt) {
        this.title = title;
        this.description = description;
        this.link = link;
        this.imageId = imageId;
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getLink() {
        return link;
    }

    public UUID getImageId() {
        return imageId;
    }

    public OffsetDateTime getStartsAt() {
        return startsAt;
    }

    public OffsetDateTime getEndsAt() {
        return endsAt;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
